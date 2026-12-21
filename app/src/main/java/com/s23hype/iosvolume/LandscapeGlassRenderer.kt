package com.s23hype.iosvolume

import android.graphics.*
import kotlin.math.*

/** Reference image proportions: track 47%, circle 13.5%, label left.
 * Fit to available screen space rather than assuming a particular phone resolution. */
internal object LandscapeGlassGeometry {
    data class Layout(val track:RectF,val route:RectF,val labelX:Float,val unit:Float)
    private fun designWidth(route:Boolean,label:Boolean)=204f+(if(route)72f else 0f)+(if(label)68f else 0f)
    fun slot(bounds:Rect,density:Float,x:Float=.5f,y:Float=0f,routeVisible:Boolean=false,labelVisible:Boolean=false):Rect{
        val unit=minOf(density,bounds.width()*.96f/designWidth(routeVisible,labelVisible),bounds.height()*.96f/80f)
        val w=(designWidth(routeVisible,labelVisible)*unit).roundToInt().coerceIn(1,bounds.width().coerceAtLeast(1))
        val h=(80f*unit).roundToInt().coerceIn(1,bounds.height().coerceAtLeast(1))
        val left=bounds.left+((bounds.width()-w)*x.coerceIn(0f,1f)).roundToInt()
        val top=bounds.top+((bounds.height()-h)*y.coerceIn(0f,1f)).roundToInt()
        return Rect(left,top,left+w,top+h)
    }
    fun layout(slot:RectF,reveal:Float,routeVisible:Boolean,labelVisible:Boolean=false,
               level:Float=.5f,stretch:Float=0f,hold:Float=0f,anchorX:Float=.5f,anchorY:Float=0f,
               exiting:Boolean=false,compact:Boolean=false):Layout{
        val w=slot.width().coerceAtLeast(1f);val h=slot.height().coerceAtLeast(1f)
        val u=min(w/designWidth(routeVisible,labelVisible),h/80f)
        val left=slot.centerX()-designWidth(routeVisible,labelVisible)*u/2f
        val track=RectF()
        HorizontalHudMotion.shape(track,u,204f*u,h,level.coerceIn(0f,1f),1f,reveal.coerceIn(0f,1f),
            stretch.coerceIn(-1f,1f),hold,anchorX,anchorY,exiting,compact)
        // Match the physical top/bottom edge at the position endpoints.
        // The shared normal bar intentionally adds an 8dp breathing gap.
        // Remove that gap only for this reference profile, not the normal bar.
        val edgeCorrection=8f*u*(2f*anchorY.coerceIn(0f,1f)-1f)
        track.offset(left+(if(labelVisible)68f*u else 0f),slot.top+edgeCorrection)
        val gap=8f*u
        val route=if(routeVisible)RectF(track.right+gap,track.top,track.right+gap+track.height(),track.bottom)else RectF()
        return Layout(track,route,left+4f*u,u*58f/96f)
    }
}

/** Portrait-style horizontal capsule with a dedicated route control. */
internal class LandscapeGlassRenderer(private val density:Float){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val text=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply{typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);isSubpixelText=true}
    private val trackSaturation=ColorMatrixColorFilter(ColorMatrix().apply{setSaturation(.78f)})
    var opticalStatus="Waiting for backdrop"
        private set
    private val speaker=SpeakerGlyph()
    private var lastReportedStatus=""
    private val trackGlass=GlasmioLens()
    private val routeGlass=GlasmioLens()
    private val rim=RectF()
    private val path=Path()
    private var cfg=VolumeSettings()
    fun configure(settings:VolumeSettings){cfg=settings}
    private fun color(a:Float,r:Int,g:Int,b:Int)=Color.argb(a.roundToInt().coerceIn(0,255),r,g,b)
    private fun frostedTrack(c:Canvas,box:RectF,soft:Shader?,vis:Float,intensity:Float,reflection:Float,pressed:Boolean=false,glass:GlasmioLens=trackGlass,touch:Float=0f){
        if(box.isEmpty)return
        val radius=box.height()*.5f
        if(glass.draw(c,box,radius,soft,(vis*255f).roundToInt(),cfg.landscapeRefraction/100f*(1f+.065f*touch),
                depth=cfg.landscapeDepth/100f,held=if(pressed)1f else touch,economy=cfg.extra(HudExtras.ECO))){
            if(glass===trackGlass)opticalStatus="Glasmio lens active"
            return
        }
        if(glass===trackGlass)opticalStatus=if(soft==null)"Waiting for live backdrop" else "Glass fallback"
        val layer=c.saveLayerAlpha(box,(vis*255f).roundToInt().coerceIn(0,255))
        paint.shader=soft;paint.style=Paint.Style.FILL;paint.color=if(soft==null)0x90353537.toInt() else Color.WHITE
        if(soft!=null)paint.colorFilter=trackSaturation
        c.drawRoundRect(box,radius,radius,paint)
        paint.shader=null;paint.colorFilter=null
        paint.color=color((if(soft==null)26f else 42f)*intensity+(if(pressed)18f else 0f),52,51,50)
        c.drawRoundRect(box,radius,radius,paint)
        rim.set(box);rim.inset(.45f*density,.45f*density)
        if(!rim.isEmpty){
            paint.style=Paint.Style.STROKE;paint.strokeWidth=.65f*density
            paint.color=color(32f+20f*reflection.coerceIn(0f,2f),246,247,249)
            c.drawRoundRect(rim,rim.height()*.5f,rim.height()*.5f,paint);paint.style=Paint.Style.FILL
        }
        c.restoreToCount(layer)
    }
    fun draw(c:Canvas,slot:RectF,level:Float,target:Float,reveal:Float,stretch:Float,velocity:Float,
             blurred:Shader?,sharp:Shader?,glyph:AudioGlyph,pressed:Boolean,engaged:Float=0f,exiting:Boolean=false,liveHud:Boolean=false):LandscapeGlassGeometry.Layout{
        val vis=reveal.coerceIn(0f,1f)
        val geo=LandscapeGlassGeometry.layout(slot,vis,cfg.landscapeShowRouteButton,cfg.landscapeShowLabel,level,stretch*cfg.motionFactor(cfg.stretchAmount),engaged,cfg.landscapePositionX,cfg.landscapeY,exiting,cfg.compactSize)
        if(vis<.003f)return geo
        val bar=geo.track
        drawTrack(c,bar,geo.unit,level,target,vis,stretch,velocity,blurred,sharp,engaged,glyph)
        val bg=if(cfg.landscapeLiveBlur)sharp ?: blurred else null
        val intensity=(cfg.landscapeGlassIntensity/100f).coerceIn(0f,2f)
        val reflection=(cfg.landscapeReflectionStrength/100f).coerceIn(0f,2f)
        val white=color(vis*247f,250,250,251)
        val iconScale=bar.height()/96f
        text.textAlign=Paint.Align.LEFT
        if(cfg.landscapeShowLabel){
            text.textSize=8f*iconScale;text.color=color(vis*220f,250,250,251)
            c.drawText("Volume",geo.labelX,bar.centerY()-3f*iconScale,text)
            text.textSize=15f*iconScale;text.color=white
            c.drawText("Slider",geo.labelX,bar.centerY()+12f*iconScale,text)
        }
        val route=geo.route
        if(!route.isEmpty){
            frostedTrack(c,route,bg,vis,intensity,reflection,pressed,routeGlass)
            val x=route.centerX();val y=route.centerY();val k=route.height()/96f
            paint.shader=null;paint.style=Paint.Style.FILL
            paint.color=color(vis*(if(pressed)62f else 32f),255,255,255)
            c.drawCircle(x,y,route.height()*.24f,paint)
            // Reference audio-route mark: concentric broadcast arcs and
            // a filled triangular emitter, independently scaled in a 24-unit box.
            val save=c.save();c.translate(x,y);c.scale(k,k)
            paint.color=white;paint.style=Paint.Style.STROKE;paint.strokeCap=Paint.Cap.ROUND;paint.strokeJoin=Paint.Join.ROUND;paint.strokeWidth=2.35f
            c.drawArc(-10.6f,-11f,10.6f,10.2f,128f,284f,false,paint)
            c.drawArc(-6.6f,-7f,6.6f,6.2f,135f,270f,false,paint)
            paint.style=Paint.Style.FILL;path.reset();path.moveTo(0f,0f);path.lineTo(-5.4f,9.4f);path.lineTo(5.4f,9.4f);path.close();c.drawPath(path,paint)
            c.restoreToCount(save)
        }
        if(liveHud && opticalStatus!=lastReportedStatus){
            lastReportedStatus=opticalStatus
            android.util.Log.i("iOSVolume","Landscape optics: "+opticalStatus+
                "; hw="+c.isHardwareAccelerated+"; sharp="+(sharp!=null)+"; soft="+(blurred!=null))
        }
        return geo
    }
    private var lastNumber=-1
    private var digits=""
    fun drawTrack(c:Canvas,bar:RectF,unit:Float,level:Float,target:Float,vis:Float,
                  stretch:Float,velocity:Float,blurred:Shader?,sharp:Shader?,engaged:Float=0f,glyph:AudioGlyph=AudioGlyph.SPEAKER){
        if(bar.isEmpty || vis<.003f)return
        val progress=level.coerceIn(0f,1f)
        val bg=if(cfg.landscapeLiveBlur)sharp ?: blurred else null
        val touch=engaged.coerceIn(0f,1f)
        val radius=bar.height()*.5f
        val line=bar.left+bar.width()*progress
        // Never paint a second translucent lens over the filled portion.
        if(progress<1f){
            val empty=c.save()
            c.clipRect(line,bar.top,bar.right,bar.bottom)
            frostedTrack(c,bar,bg,vis,cfg.landscapeGlassIntensity/100f,cfg.landscapeReflectionStrength/100f,touch=touch)
            c.restoreToCount(empty)
        }
        if(progress>0f){
            val filled=c.save()
            c.clipRect(bar.left,bar.top,line,bar.bottom)
            paint.shader=null;paint.style=Paint.Style.FILL
            paint.color=color(vis*255f,255,255,255)
            c.drawRoundRect(bar,radius,radius,paint)
            c.restoreToCount(filled)
        }
        val iconScale=bar.height()/96f
        val ix=bar.left+bar.height()*.51f
        val value=(target.coerceIn(0f,1f)*100f).roundToInt()
        if(lastNumber!=value){lastNumber=value;digits=value.toString()}
        text.textAlign=Paint.Align.RIGHT;text.textSize=bar.height()*.26f
        val baseline=bar.centerY()-(text.ascent()+text.descent())*.5f
        // Split both glyphs at the exact same animated boundary as the fill.
        for(side in 0..1){
            val full=side==0
            val left=if(full)bar.left else line
            val right=if(full)line else bar.right
            if(right<=left)continue
            val save=c.save();c.clipRect(left,bar.top,right,bar.bottom)
            val ink=if(full)color(vis*195f,65,65,71) else color(vis*243f,248,248,250)
            if(cfg.extra(HudExtras.SPEAKER))speaker.drawStyled(c,ix,bar.centerY(),iconScale*1.35f,progress,ink,glyph,true)
            else speaker.draw(c,ix,bar.centerY(),iconScale*1.35f,progress,ink,glyph)
            text.color=ink
            if(cfg.landscapeShowNumber)c.drawText(digits,bar.right-bar.height()*.33f,baseline,text)
            c.restoreToCount(save)
        }
    }
}
