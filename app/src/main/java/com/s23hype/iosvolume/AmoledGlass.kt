package com.s23hype.iosvolume

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.widget.Switch
import kotlin.math.min

/** App-only material. No wallpaper access, screen capture, or ongoing animation. */
internal object AmoledGlass {
    fun card(context: Context, radius: Float, raised: Boolean = false): Drawable =
        GlassCard(context.resources.displayMetrics.density, radius, raised)

    fun ripple(context: Context, radius: Float, raised: Boolean = false): Drawable {
        val mask = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = radius * context.resources.displayMetrics.density
        }
        return RippleDrawable(ColorStateList.valueOf(0x2cffffff), card(context, radius, raised), mask)
    }

    fun styleSwitch(view: Switch) {
        val states = arrayOf(intArrayOf(-android.R.attr.state_enabled),
            intArrayOf(android.R.attr.state_checked), intArrayOf())
        view.thumbTintList = ColorStateList(states, intArrayOf(0xff74747d.toInt(),0xfff6f7ff.toInt(),0xffb6b7c1.toInt()))
        view.trackTintList = ColorStateList(states, intArrayOf(0xff17171a.toInt(),0xff8397b8.toInt(),0xff34343b.toInt()))
        view.splitTrack = false
        view.switchPadding = (12 * view.resources.displayMetrics.density).toInt()
    }
}

/** Cached gradients keep long settings pages cheap to scroll. */
private class GlassCard(private val density: Float, private val radiusDp: Float,
                        private val raised: Boolean): Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val rim = RectF()
    private val lens=SettingsLens()
    private var body: Shader? = null
    private var edge: Shader? = null
    private var sheen: Shader? = null
    private var opacity = 255
    private var filter: ColorFilter? = null

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        rect.set(bounds)
        rim.set(rect); rim.inset(density*.55f,density*.55f)
        if (rect.isEmpty) return
        val colors = if (raised) intArrayOf(0xff366692.toInt(),0xff1d3056.toInt(),0xff222043.toInt(),0xff483a70.toInt())
            else intArrayOf(0xff193258.toInt(),0xff111931.toInt(),0xff0e1226.toInt(),0xff30224c.toInt())
        body = LinearGradient(rect.left,rect.top,rect.right,rect.bottom,colors,floatArrayOf(0f,.26f,.70f,1f),Shader.TileMode.CLAMP)
        edge = LinearGradient(rect.left,rect.top,rect.right,rect.bottom,
            intArrayOf(0x88e0ebff.toInt(),0x20ffffff,0x14ffffff,0x668ea0c4),floatArrayOf(0f,.25f,.64f,1f),Shader.TileMode.CLAMP)
        sheen = RadialGradient(rect.left+rect.width()*.18f,rect.top,rect.width().coerceAtLeast(1f)*.80f,
            intArrayOf(if(raised)0x257a9cdb else 0x107b9edc,0x00000000),null,Shader.TileMode.CLAMP)
    }
    override fun draw(canvas: Canvas) {
        if (rect.isEmpty) return
        val radius = (radiusDp*density).coerceAtMost(min(rect.width(),rect.height())*.5f)
        paint.color = Color.WHITE;paint.alpha=opacity;paint.colorFilter=filter;paint.style=Paint.Style.FILL
        if(filter!=null || !lens.draw(canvas,rect,radius,body,raised,opacity)){paint.shader=body;canvas.drawRoundRect(rect,radius,radius,paint)}
        paint.shader=sheen;canvas.drawRoundRect(rect,radius,radius,paint)
        if(!rim.isEmpty){
            paint.shader=edge;paint.style=Paint.Style.STROKE;paint.strokeWidth=density*.85f
            canvas.drawRoundRect(rim,(radius-density*.55f).coerceAtLeast(0f),(radius-density*.55f).coerceAtLeast(0f),paint)
        }
        paint.shader=null;paint.style=Paint.Style.FILL
    }
    override fun getOutline(outline: Outline) {
        outline.setRoundRect(bounds,(radiusDp*density).coerceAtMost(min(bounds.width(),bounds.height())*.5f))
        outline.alpha=opacity/255f
    }
    override fun setAlpha(alpha: Int) { opacity=alpha.coerceIn(0,255);invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { filter=colorFilter;invalidateSelf() }
    @Deprecated("Deprecated in Android") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Decorative optical preview on a synthetic gradient, independent of actual audio. */
internal class GlassHero(context: Context): View(context) {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val r=RectF()
    private val lens=SettingsLens()
    private val source=LinearGradient(-100f,-70f,100f,70f,
        intArrayOf(0xff1d2331.toInt(),0xff738bb0.toInt(),0xff242837.toInt(),0xff887da5.toInt()),null,Shader.TileMode.CLAMP)
    private val rim=LinearGradient(-100f,-70f,100f,70f,intArrayOf(0xfff3f6ff.toInt(),0x30ffffff,0xffa1b7df.toInt()),null,Shader.TileMode.CLAMP)
    private val glow=RadialGradient(0f,0f,100f,intArrayOf(0x4c7b9acb,0x187b9acb,0x007b9acb),null,Shader.TileMode.CLAMP)
    private val clip=Path()
    init { importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val scale=min(width/236f,height/164f)
        if(scale<=0f)return
        val save=canvas.save()
        canvas.translate(width*.5f,height*.5f);canvas.scale(scale,scale)
        p.color=Color.WHITE;p.shader=glow;canvas.drawCircle(0f,0f,100f,p);p.shader=null
        capsule(canvas,-51f,12f,29f,91f,.38f,-12f)
        capsule(canvas,52f,10f,32f,104f,.67f,12f)
        capsule(canvas,0f,-1f,47f,137f,.56f,0f)
        canvas.restoreToCount(save)
    }
    private fun capsule(c:Canvas,x:Float,y:Float,w:Float,h:Float,fill:Float,rotation:Float){
        val save=c.save();c.rotate(rotation,x,y)
        r.set(x-w/2,y-h/2,x+w/2,y+h/2);val rad=w/2
        p.shader=null;p.color=0x99000000.toInt()
        c.drawRoundRect(r.left+2,r.top+4,r.right+2,r.bottom+4,rad,rad,p)
        if(!lens.draw(c,r,rad,source,true,235)){
            p.color=Color.WHITE;p.shader=source;c.drawRoundRect(r,rad,rad,p);p.shader=null
        }
        clip.reset();clip.addRoundRect(r,rad,rad,Path.Direction.CW)
        val clipped=c.save();c.clipPath(clip);p.shader=null;p.color=0xeaf0f4ff.toInt()
        c.drawRect(r.left,r.bottom-r.height()*fill,r.right,r.bottom,p);c.restoreToCount(clipped)
        p.color=Color.WHITE;p.shader=rim;p.style=Paint.Style.STROKE;p.strokeWidth=1.1f
        c.drawRoundRect(r,rad,rad,p);p.shader=null;p.style=Paint.Style.FILL
        p.color=0xff373f50.toInt()
        val cy=r.bottom-16f;val cx=r.centerX()
        c.drawRoundRect(cx-6f,cy-3f,cx-2f,cy+3f,1f,1f,p)
        clip.reset();clip.moveTo(cx-2f,cy-3f);clip.lineTo(cx+3f,cy-7f);clip.lineTo(cx+3f,cy+7f);clip.lineTo(cx-2f,cy+3f);clip.close();c.drawPath(clip,p)
        p.style=Paint.Style.STROKE;p.strokeWidth=1.25f;p.strokeCap=Paint.Cap.ROUND
        c.drawArc(cx,cy-6f,cx+10f,cy+6f,-53f,106f,false,p);p.style=Paint.Style.FILL
        c.restoreToCount(save)
    }
}

/** Vector symbols rather than font-dependent decorative characters. */
internal class GlassMenuIcon(context:Context,private val page:Int):View(context){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        color=0xffd5e0f7.toInt();style=Paint.Style.STROKE;strokeWidth=1.65f;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND
    }
    private val path=Path()
    init{importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO}
    override fun onDraw(c:Canvas){
        val s=min(width,height)/48f;if(s<=0f)return
        val save=c.save();c.translate(width/2f,height/2f);c.scale(s,s)
        when(page){
            1->{path.reset();path.moveTo(0f,-12f);path.lineTo(12f,0f);path.lineTo(0f,12f);path.lineTo(-12f,0f);path.close();c.drawPath(path,p);c.drawLine(-6f,0f,0f,-6f,p)}
            2->{c.drawCircle(0f,0f,8f,p);for(i in 0..7){val a=i*Math.PI/4;c.drawLine((kotlin.math.cos(a)*11).toFloat(),(kotlin.math.sin(a)*11).toFloat(),(kotlin.math.cos(a)*14).toFloat(),(kotlin.math.sin(a)*14).toFloat(),p)}}
            3->{path.reset();path.moveTo(-13f,3f);path.cubicTo(-8f,3f,-8f,-9f,-3f,-9f);path.cubicTo(2f,-9f,2f,9f,7f,9f);path.cubicTo(10f,9f,10f,0f,13f,0f);c.drawPath(path,p)}
            4->{for(i in 0..2){val x=-9f+i*9f;c.drawLine(x,-12f,x,12f,p);val y=if(i==1)5f else -4f;c.drawRoundRect(x-3f,y-3f,x+3f,y+3f,2f,2f,p)}}
            5->{c.drawCircle(0f,0f,12f,p);c.drawLine(0f,-1f,0f,7f,p);c.drawPoint(0f,-6f,p)}
            else->{path.reset();path.moveTo(-12f,8f);path.cubicTo(-4f,8f,-5f,-10f,2f,-6f);path.cubicTo(7f,-3f,6f,4f,12f,-9f);c.drawPath(path,p);c.drawLine(6f,-9f,12f,-9f,p);c.drawLine(12f,-9f,12f,-3f,p)}
        }
        c.restoreToCount(save)
    }
}

// Glasmio 0.1.7 © NEORUAA, Apache 2.0. Reuse the same rounded field and
// optical transfer as the HUD. Only app-owned colors are sampled here.
internal class SettingsLens {
    private var effect:RuntimeShader?=null
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private var disabled=false
    fun draw(c:Canvas,box:RectF,r:Float,source:Shader?,raised:Boolean,alpha:Int=255):Boolean{
        if(disabled || !c.isHardwareAccelerated || source==null || box.isEmpty || r<=0f)return false
        return try{
            val lens=effect ?: RuntimeShader(code).also{effect=it}
            lens.setInputShader("backdrop",source)
            lens.setFloatUniform("origin",box.left,box.top)
            lens.setFloatUniform("size",box.width(),box.height())
            lens.setFloatUniform("cornerRadii",r,r,r,r)
            lens.setFloatUniform("amount",if(raised)1f else 0f)
            paint.shader=lens
            paint.alpha=alpha
            c.drawRect(box,paint)
            true
        }catch(e:RuntimeException){
            disabled=true
            android.util.Log.w("iOSVolume","Settings glass fallback",e)
            false
        }
    }
    companion object {
        private val code=PortraitGlassLens.SOURCE.substringBefore("float3 nativeGlassStraightColor")+"""
half4 main(float2 xy) {
    float3 f = glassField(xy-origin, 0.0);
    float mask = clamp(0.5-f.x,0.0,1.0);
    if (mask<=0.0) return half4(0.0);
    float r = max(1.0,cornerRadii.x);
    float offset = nativeGlassDisplacement(f.x,1.7/r,-0.83*r);
    float3 scene = float3(nativeGlassSample(xy + f.yz*offset,0.0).rgb);
    float u = clamp(-f.x/max(1.4,r*0.09),0.0,1.0);
    float rim = 1.0-u*u*(3.0-2.0*u);
    float shine = dot(f.yz,float2(-0.57,-0.82));
    float3 rgb = scene*(0.78+0.12*amount)+float3(0.02,0.034,0.061);
    rgb += rim*(0.08+0.28*shine*shine)+0.045*max(shine,0.0)*(1.0/(1.0+7.0*abs(f.x)/r));
    float a = mask*(0.79+0.16*amount);
    return half4(clamp(rgb,0.0,1.0)*a,a);
}
"""
    }
}
