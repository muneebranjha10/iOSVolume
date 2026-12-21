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

/** Draw the optical body and inner moving membrane from separately mapped
 * blurred and sharp textures. No capture is performed in this renderer. */
internal class LandscapeGlassRenderer(private val density:Float){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val text=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply{typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);isSubpixelText=true}
    private val trackSaturation=ColorMatrixColorFilter(ColorMatrix().apply{setSaturation(.78f)})
    private val referenceLens=ReferenceVolumeLens(density)
    private val fullLens=LandscapeFullGlass(density)
    private val glassFill=GlassBoardPillOptics(density)
    private val fallbackLens=LiquidMaterial(density)
    var opticalStatus="Waiting for backdrop"
        private set
    private val speaker=SpeakerGlyph()
    private var lastReportedStatus=""
    private val trackGlass=GlasmioLens()
    private val routeGlass=GlasmioLens()
    private val fillGlass=GlasmioLens()
    private val inner=RectF()
    private val rim=RectF()
    private val path=Path()
    private var cfg=VolumeSettings()
    fun configure(settings:VolumeSettings){
        cfg=settings
        // Standard-bar compatibility remains a separate preference. This profile
        // uses its own Liquid Fill switch to opt out of GPU optics.
        fallbackLens.configure(settings.copy(volumeTheme=2,bodyRefraction=false,refractionPercent=145,reflectionPercent=settings.landscapeReflectionStrength,liquidBlur=false,safeGlass=false))
    }
    private fun color(a:Float,r:Int,g:Int,b:Int)=Color.argb(a.roundToInt().coerceIn(0,255),r,g,b)
    private fun material(c:Canvas,box:RectF,source:Shader?,vis:Float,intensity:Float,pressed:Boolean=false){
        if(box.isEmpty)return
        val radius=box.height()/2f
        paint.style=Paint.Style.FILL;paint.shader=null
        if(source!=null){
            paint.color=Color.WHITE;paint.alpha=(vis*225).toInt();paint.shader=source
            c.drawRoundRect(box,radius,radius,paint);paint.shader=null
        }
        paint.color=color(vis*(if(source==null)165f else 76f)*intensity,34,32,31)
        c.drawRoundRect(box,radius,radius,paint)
        paint.color=Color.WHITE;paint.alpha=(vis*255).toInt()
        paint.shader=LinearGradient(box.left,box.top,box.right,box.bottom,
            intArrayOf(0x24ffffff,0x04ffffff,0x17a5b5c5,0x342a2524),null,Shader.TileMode.CLAMP)
        c.drawRoundRect(box,radius,radius,paint);paint.shader=null
        if(pressed){paint.color=color(vis*40f,255,255,255);c.drawRoundRect(box,radius,radius,paint)}
        rim.set(box);rim.inset(.55f*density,.55f*density)
        if(!rim.isEmpty){
            paint.style=Paint.Style.STROKE;paint.strokeWidth=.8f*density
            paint.color=Color.WHITE;paint.alpha=(vis*255).toInt()
            paint.shader=LinearGradient(box.left,box.top,box.right,box.bottom,intArrayOf(0x64ffffff,0x22ffffff,0x40ffffff),null,Shader.TileMode.CLAMP)
            c.drawRoundRect(rim,rim.height()/2f,rim.height()/2f,paint);paint.shader=null;paint.style=Paint.Style.FILL
        }
    }
    private fun frostedTrack(c:Canvas,box:RectF,soft:Shader?,vis:Float,intensity:Float,reflection:Float,pressed:Boolean=false,glass:GlasmioLens=trackGlass){
        if(box.isEmpty)return
        val radius=box.height()*.5f
        if(glass.draw(c,box,radius,soft,(vis*255f).roundToInt(),cfg.landscapeRefraction/100f,
                depth=cfg.landscapeDepth/100f,held=if(pressed)1f else 0f,economy=cfg.extra(HudExtras.ECO)))return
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
        drawTrack(c,bar,geo.unit,level,target,vis,stretch,velocity,blurred,sharp,engaged)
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
    /** Shared reference track: the expanded mixer must not replace the primary
     * media lens with the standard solid fill during its opening/closing morph. */
    fun drawTrack(c:Canvas,bar:RectF,unit:Float,level:Float,target:Float,vis:Float,
                  stretch:Float,velocity:Float,blurred:Shader?,sharp:Shader?,engaged:Float=0f){
        if(bar.isEmpty || vis<.003f)return
        val u=unit
        val intensity=(cfg.landscapeGlassIntensity/100f).coerceIn(0f,2f)
        val reflection=(cfg.landscapeReflectionStrength/100f).coerceIn(0f,2f)
        // Match the portrait chamber. Only fall back to a soft frame when sharp is absent.
        val bg=if(cfg.landscapeLiveBlur)sharp ?: blurred else null
        val source=if(cfg.landscapeLiveBlur && bg!=null)sharp else null
        val softSource=blurred ?: bg
        val tint=0x66333333
        // Use the same sharp glass layer for the outer track and the output button.
        // Partial alpha at rest would leak the sharp scene through.
        frostedTrack(c,bar,bg,vis,intensity,reflection)
        opticalStatus=when{!cfg.landscapeLiveBlur->"Live backdrop disabled";bg==null->"Waiting for live backdrop";source==null->"Waiting for sharp sample";else->"Live backdrop active"}
        val touch=if(cfg.landscapeLiquidFill)engaged.coerceIn(0f,1f) else 0f
        val inset=5f*u
        val usable=(bar.width()-2*inset).coerceAtLeast(1f)
        val progress=level.coerceIn(0f,1f)
        // The spring moves the level; optical deformation must never extend
        // glass beyond the current animated progress.
        val fillWidth=usable*progress
        if(fillWidth>u*.5f){
            val squeeze=if(cfg.landscapeLiquidFill)(abs(stretch).coerceIn(0f,1f)*1.8f+touch*1.1f)*u else 0f
            inner.set(bar.left+inset,bar.top+inset+squeeze,bar.left+inset+fillWidth,bar.bottom-inset-squeeze)
            val rr=min(inner.height()/2f,inner.width()/2f)
            if(!inner.isEmpty){
                val saved=c.save();path.reset();path.addRoundRect(inner,rr,rr,Path.Direction.CW);c.clipPath(path)
                val opticalSource=source
                val morphEnergy=if(cfg.landscapeLiquidFill)(touch*.55f+abs(stretch)*.85f+abs(velocity)*.28f).coerceIn(0f,1f) else 0f
                val flow=(stretch*.60f+velocity*.16f).coerceIn(-1f,1f)
                val nativeDrawn=cfg.landscapeLiquidFill && fillGlass.draw(c,inner,rr,opticalSource,
                    (vis*255).roundToInt(),cfg.landscapeRefraction/100f*(1f+.12f*morphEnergy),
                    depth=cfg.landscapeDepth/100f,spectral=cfg.landscapeDispersion>100 && !cfg.extra(HudExtras.ECO),
                    held=touch,economy=cfg.extra(HudExtras.ECO))
                val primary=nativeDrawn || cfg.landscapeLiquidFill && opticalSource!=null && softSource!=null &&
                    referenceLens.draw(c,inner,opticalSource,softSource,vis,morphEnergy,flow,reflection,.13f*intensity,cfg.landscapeRefraction/100f,cfg.landscapeClarity/100f,cfg.landscapeDispersion/100f,cfg.landscapeDepth/100f,cfg.extra(HudExtras.ADAPTIVE),cfg.extra(HudExtras.ECO))
                val imported=!primary && cfg.landscapeLiquidFill && opticalSource!=null && softSource!=null &&
                    fullLens.draw(c,inner,opticalSource,softSource,vis,morphEnergy,flow,reflection,.17f*intensity)
                val pillFallback=!primary && !imported && cfg.landscapeLiquidFill && opticalSource!=null && softSource!=null &&
                    glassFill.draw(c,inner,opticalSource,softSource,vis,.72f,1f,1f,.48f,reflection*.88f,morphEnergy,tint,lensMode=1f,flow=flow)
                val optical=primary || imported || pillFallback || (cfg.landscapeLiquidFill && opticalSource!=null && softSource!=null &&
                    fallbackLens.draw(c,paint,inner,rr,opticalSource,(vis*255).toInt(),0x30282828,volumeOptics=true,heavy=true,softSource=softSource))
                opticalStatus=when{!cfg.landscapeLiquidFill->"Liquid fill disabled";!cfg.landscapeLiveBlur->"Live backdrop disabled";source==null->"Waiting for sharp backdrop";nativeDrawn->"Glasmio lens active";primary->referenceLens.status;imported->"Full GlassBoard fallback: "+referenceLens.status;optical->"Alternate optical fallback: "+referenceLens.status;else->"No GPU lens: "+referenceLens.status}
                if(!optical && bg!=null){paint.color=Color.WHITE;paint.alpha=(vis*230).toInt();paint.shader=bg;c.drawRoundRect(inner,rr,rr,paint);paint.shader=null}
                if(!optical){paint.color=color(vis*(if(bg==null)105f else 65f)*intensity,45,43,43);c.drawRoundRect(inner,rr,rr,paint)}
                // Never paint a fake highlight patch when the GPU lens fails.
                // The explicit fallback status distinguishes frosted glass from refraction.
                c.restoreToCount(saved)
                if(!optical || nativeDrawn){
                paint.style=Paint.Style.STROKE;paint.strokeWidth=max(.65f,u*1.15f)
                paint.color=Color.WHITE;paint.alpha=(vis*min(1f,reflection)*255f).toInt()
                paint.shader=LinearGradient(inner.left,inner.bottom,inner.right,inner.top,intArrayOf(0x66ffffff,0x42ffffff,0x8bc4e3ff.toInt()),null,Shader.TileMode.CLAMP)
                rim.set(inner);rim.inset(u*.45f,u*.45f)
                if(!rim.isEmpty)c.drawRoundRect(rim,min(rim.height(),rim.width())/2f,min(rim.height(),rim.width())/2f,paint)
                paint.shader=null;paint.style=Paint.Style.FILL
                }
            }
        }
        // The speaker stays permanent; label, route and numerical level are independent.
        val white=color(vis*247f,250,250,251)
        val iconScale=bar.height()/96f
        val ix=bar.left+43f*iconScale
        if(cfg.extra(HudExtras.SPEAKER))speaker.drawStyled(c,ix,bar.centerY(),iconScale*.94f,progress,white,AudioGlyph.SPEAKER,true)
        else speaker.draw(c,ix,bar.centerY(),iconScale*.94f,progress,white,AudioGlyph.SPEAKER)
        text.color=white;text.textAlign=Paint.Align.LEFT;text.textSize=16f*iconScale
        if(cfg.extra(HudExtras.ADAPTIVE))text.setShadowLayer(max(1f,iconScale*2f),0f,0f,0xcc000000.toInt())else text.clearShadowLayer()
        if(cfg.landscapeShowNumber)c.drawText((target.coerceIn(0f,1f)*100f).roundToInt().toString(),bar.left+69f*iconScale,bar.centerY()-(text.ascent()+text.descent())*.5f,text)
    }

}
