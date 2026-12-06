package com.s23hype.iosvolume

import android.graphics.*
import kotlin.math.*

/** Reference image proportions: track 47%, circle 13.5%, label left.
 * Fit to available screen space rather than assuming a particular phone resolution. */
internal object LandscapeGlassGeometry {
    data class Layout(val track:RectF,val route:RectF,val labelX:Float,val unit:Float)
    fun slot(bounds:Rect,density:Float,x:Float=.5f,y:Float=0f):Rect{
        val w=(bounds.width()*.86f).roundToInt().coerceIn(1,bounds.width().coerceAtLeast(1))
        val h=max(80f*density,min(bounds.height()*.28f,bounds.width()*.165f)).roundToInt().coerceIn(1,bounds.height().coerceAtLeast(1))
        val left=bounds.left+((bounds.width()-w)*x.coerceIn(0f,1f)).roundToInt()
        val top=bounds.top+((bounds.height()-h)*y.coerceIn(0f,1f)).roundToInt()
        return Rect(left,top,left+w,top+h)
    }
    fun layout(slot:RectF,reveal:Float,routeVisible:Boolean):Layout{
        val w=slot.width().coerceAtLeast(1f);val h=slot.height().coerceAtLeast(1f)
        val vis=reveal.coerceIn(0f,1f)
        val u=min(w/666f,h/116f)
        val cy=slot.centerY()-24f*u*(1f-vis)
        val trackW=333f*u*(.72f+.28f*vis);val trackH=96f*u*(.55f+.45f*vis)
        val cx=slot.left+w*(if(routeVisible).565f else .5f)
        val track=RectF(cx-trackW/2f,cy-trackH/2f,cx+trackW/2f,cy+trackH/2f)
        val gap=14f*u
        val route=if(routeVisible)RectF(track.right+gap,track.top,track.right+gap+trackH,track.bottom)else RectF()
        return Layout(track,route,slot.left+w*.035f,u)
    }
}

/** Draw the optical body and inner moving membrane from separately mapped
 * blurred and sharp textures. No capture is performed in this renderer. */
internal class LandscapeGlassRenderer(private val density:Float){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val text=Paint(Paint.ANTI_ALIAS_FLAG).apply{typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)}
    private val glassTrack=GlassBoardPillOptics(density)
    private val glassFill=GlassBoardPillOptics(density)
    private val glassRoute=GlassBoardPillOptics(density)
    private val fallbackLens=LiquidMaterial(density)
    var opticalStatus="Waiting for backdrop"
        private set
    private val speaker=SpeakerGlyph()
    private val inner=RectF()
    private val rim=RectF()
    private val path=Path()
    private var cfg=VolumeSettings()
    fun configure(settings:VolumeSettings){
        cfg=settings
        fallbackLens.configure(settings.copy(volumeTheme=2,bodyRefraction=false,refractionPercent=145,reflectionPercent=settings.landscapeReflectionStrength,liquidBlur=false))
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
    fun draw(c:Canvas,slot:RectF,level:Float,target:Float,reveal:Float,stretch:Float,velocity:Float,
             blurred:Shader?,sharp:Shader?,glyph:AudioGlyph,pressed:Boolean):LandscapeGlassGeometry.Layout{
        val vis=reveal.coerceIn(0f,1f)
        val geo=LandscapeGlassGeometry.layout(slot,vis,cfg.landscapeShowRouteButton)
        if(vis<.003f)return geo
        val u=geo.unit;val bar=geo.track
        val intensity=(cfg.landscapeGlassIntensity/100f).coerceIn(0f,2f)
        val reflection=(cfg.landscapeReflectionStrength/100f).coerceIn(0f,2f)
        val bg=if(cfg.landscapeLiveBlur)blurred ?: sharp else null
        val source=if(cfg.landscapeLiveBlur)sharp ?: blurred else null
        val sceneSource=source ?: LinearGradient(bar.left,bar.top,bar.right,bar.bottom,intArrayOf(0xff6d7783.toInt(),0xff282d35.toInt(),0xff4b505b.toInt()),null,Shader.TileMode.CLAMP)
        val softSource=bg ?: sceneSource
        val tint=Color.rgb((42*intensity).roundToInt().coerceIn(0,255),(40*intensity).roundToInt().coerceIn(0,255),(40*intensity).roundToInt().coerceIn(0,255))
        val trackOptical=!cfg.safeGlass && glassTrack.draw(c,bar,sceneSource,softSource,vis*.96f,1f,.78f,.85f,.48f,reflection*.85f,0f,tint)
        if(!trackOptical)material(c,bar,bg,vis,intensity)
        opticalStatus=when{cfg.safeGlass->"Compatibility mode";source==null && cfg.landscapeLiveBlur->"Waiting for backdrop";trackOptical->"GlassBoard shader active";else->"Optical fallback"}
        val inset=6f*u
        val usable=(bar.width()-2*inset).coerceAtLeast(1f)
        val progress=level.coerceIn(0f,1f)
        val elastic=if(cfg.landscapeLiquidFill)(stretch*15f+velocity*4f).coerceIn(-24f,24f)*u else 0f
        val fillWidth=(usable*progress+elastic*progress*(1f-progress)*4f).coerceIn(0f,usable)
        if(fillWidth>u*.5f){
            val squeeze=if(cfg.landscapeLiquidFill)abs(stretch).coerceIn(0f,1f)*3.2f*u else 0f
            inner.set(bar.left+inset,bar.top+inset+squeeze,bar.left+inset+fillWidth,bar.bottom-inset-squeeze)
            val rr=min(inner.height()/2f,inner.width()/2f)
            if(!inner.isEmpty){
                val saved=c.save();path.reset();path.addRoundRect(inner,rr,rr,Path.Direction.CW);c.clipPath(path)
                val opticalSource=sceneSource
                val morphEnergy=if(cfg.landscapeLiquidFill)(abs(stretch)*.85f+abs(velocity)*.28f).coerceIn(0f,1f) else 0f
                val optical=cfg.landscapeLiquidFill && !cfg.safeGlass && (glassFill.draw(c,inner,opticalSource,softSource,vis,.86f,1f,1f,.65f,reflection,morphEnergy,tint) ||
                    fallbackLens.draw(c,paint,inner,rr,opticalSource,(vis*255).toInt(),0x30282828,volumeOptics=true,heavy=true,softSource=softSource))
                if(!optical && bg!=null){paint.color=Color.WHITE;paint.alpha=(vis*230).toInt();paint.shader=bg;c.drawRoundRect(inner,rr,rr,paint);paint.shader=null}
                if(!optical){paint.color=color(vis*(if(bg==null)105f else 65f)*intensity,45,43,43);c.drawRoundRect(inner,rr,rr,paint)}
                if(cfg.landscapeLiquidFill && reflection>0f){
                    val glowX=inner.right-inner.height()*(.20f+.15f*stretch.coerceIn(-1f,1f))
                    val glowY=inner.top+inner.height()*.13f
                    paint.color=Color.WHITE;paint.alpha=(vis*min(1f,reflection)*225f).toInt()
                    paint.shader=RadialGradient(glowX,glowY,inner.height()*.62f,
                        intArrayOf(0xb9d9f0ff.toInt(),0x386b9bbe,0x00000000),floatArrayOf(0f,.46f,1f),Shader.TileMode.CLAMP)
                    c.drawRoundRect(inner,rr,rr,paint);paint.shader=null
                }
                c.restoreToCount(saved)
                if(!optical){
                paint.style=Paint.Style.STROKE;paint.strokeWidth=max(.65f,u*1.15f)
                paint.color=Color.WHITE;paint.alpha=(vis*min(1f,reflection)*255f).toInt()
                paint.shader=LinearGradient(inner.left,inner.bottom,inner.right,inner.top,intArrayOf(0x66ffffff,0x42ffffff,0x8bc4e3ff.toInt()),null,Shader.TileMode.CLAMP)
                rim.set(inner);rim.inset(u*.45f,u*.45f)
                if(!rim.isEmpty)c.drawRoundRect(rim,min(rim.height(),rim.width())/2f,min(rim.height(),rim.width())/2f,paint)
                paint.shader=null;paint.style=Paint.Style.FILL
                }
            }
        }
        val white=color(vis*245f,246,247,249)
        if(cfg.landscapeShowSpeaker)speaker.draw(c,bar.left+42f*u,bar.centerY(),u*.78f,progress,white,glyph)
        text.color=white;text.textAlign=Paint.Align.LEFT;text.textSize=16f*u
        if(cfg.landscapeShowNumber)c.drawText((target.coerceIn(0f,1f)*100f).roundToInt().toString(),bar.left+(if(cfg.landscapeShowSpeaker)62f else 32f)*u,bar.centerY()-(text.ascent()+text.descent())*.5f,text)
        if(cfg.landscapeShowLabel){
            text.textSize=9f*u;text.color=color(vis*215f,245,245,247)
            c.drawText("Volume",geo.labelX,bar.centerY()-4f*u,text)
            text.textSize=17f*u;text.color=white;c.drawText("Slider",geo.labelX,bar.centerY()+13f*u,text)
        }
        if(cfg.landscapeShowRouteButton){
            val route=geo.route
            if(cfg.safeGlass || !glassRoute.draw(c,route,sceneSource,softSource,vis*.96f,1f,.78f,.85f,.48f,reflection*.85f,if(pressed).60f else 0f,tint))material(c,route,bg,vis,intensity,pressed)
            val x=route.centerX();val y=route.centerY();val rr=route.height()*.23f
            paint.shader=null;paint.style=Paint.Style.FILL;paint.color=color(vis*(if(pressed)65f else 32f),255,255,255);c.drawCircle(x,y,rr,paint)
            // Clean concentric audio-output glyph, with a solid centered AirPlay-style wedge.
            paint.color=white;paint.style=Paint.Style.STROKE;paint.strokeCap=Paint.Cap.ROUND;paint.strokeWidth=1.9f*u
            c.drawArc(x-10.5f*u,y-11f*u,x+10.5f*u,y+10f*u,132f,276f,false,paint)
            c.drawArc(x-6.4f*u,y-7f*u,x+6.4f*u,y+5.8f*u,132f,276f,false,paint)
            paint.style=Paint.Style.FILL;path.reset();path.moveTo(x,y+.4f*u);path.lineTo(x-5.7f*u,y+9.3f*u);path.lineTo(x+5.7f*u,y+9.3f*u);path.close();c.drawPath(path,paint)
        }
        return geo
    }
}
