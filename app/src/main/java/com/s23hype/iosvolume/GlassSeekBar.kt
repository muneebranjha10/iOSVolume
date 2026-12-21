package com.s23hype.iosvolume

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.SeekBar
import kotlin.math.min

/**
 * Native SeekBar semantics (touch, keyboard, accessibility and RTL) with an
 * independently rendered glass thumb. No background capture or infinite animator.
 */
internal class GlassSeekBar(context:Context):SeekBar(context){
    private val d=resources.displayMetrics.density
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val track=RectF()
    private val knob=RectF()
    private val rim=RectF()
    private val active=RectF()
    private val lens=GlasmioLens()
    // Reconstruct the track under the moving lens in view coordinates.
    // The refraction now bends both track edges and the active/inactive split.
    private val glassTrack by lazy {
        runCatching { RuntimeShader("""
            uniform shader colors;
            uniform float4 geometry;
            uniform float direction;
            uniform float splitX;
            half4 main(float2 p) {
                float2 center = float2(clamp(p.x, geometry.x, geometry.y), geometry.z);
                float dist = distance(p, center);
                float inside = 1.0 - smoothstep(geometry.w-0.8, geometry.w+0.8, dist);
                float lit = 1.0 - smoothstep(-1.0, 1.0, (p.x-splitX)*direction-0.01);
                half3 base = half3(0.16,0.22,0.32);
                half3 rail = mix(half3(0.22,0.27,0.36),colors.eval(p).rgb,half(lit));
                return half4(mix(base,rail,half(inside)),1.0);
            }
        """.trimIndent()) }.getOrNull()
    }
    private val matrix=Matrix()
    private val accent=LinearGradient(0f,0f,1f,0f,intArrayOf(0xff55c3ff.toInt(),0xffe5efff.toInt()),null,Shader.TileMode.CLAMP)
    private val spectrum=LinearGradient(0f,0f,1f,0f,intArrayOf(0xffff5050.toInt(),0xffffeb48.toInt(),0xff45e66b.toInt(),0xff42e9e9.toInt(),0xff4b73ff.toInt(),0xffdc50fa.toInt(),0xffff5050.toInt()),null,Shader.TileMode.CLAMP)
    private val body=LinearGradient(0f,0f,0f,1f,intArrayOf(0xd8f3fbff.toInt(),0x697f9dbf,0xb8b8d2ef.toInt()),floatArrayOf(0f,.52f,1f),Shader.TileMode.CLAMP)
    private val bevel=LinearGradient(0f,0f,0f,1f,intArrayOf(0xf0ffffff.toInt(),0x329bb7dc,0xc0cce6ff.toInt()),null,Shader.TileMode.CLAMP)
    private var held=0f
    private var holdAnim:ValueAnimator?=null
    private var targetHeld=0f
    var hueTrack=false
        set(value){field=value;invalidate()}
    init{
        background=null
        progressDrawable=ColorDrawable(Color.TRANSPARENT)
        thumb=GradientDrawable().apply{setColor(Color.TRANSPARENT);setSize(px(34f).toInt(),px(25f).toInt())}
        thumbOffset=thumb.intrinsicWidth/2
        setPadding(px(25f).toInt(),0,px(25f).toInt(),0)
        splitTrack=false
        minimumHeight=px(44f).toInt()
    }
    private fun px(v:Float)=v*d
    private fun animateHeld(to:Float){
        if(targetHeld==to)return
        targetHeld=to;holdAnim?.cancel()
        if(!ValueAnimator.areAnimatorsEnabled()){held=to;invalidate();return}
        holdAnim=ValueAnimator.ofFloat(held,to).apply{
            duration=if(to>0f)120L else 300L
            interpolator=if(to>0f)PathInterpolator(.19f,.8f,.25f,1f) else android.view.animation.OvershootInterpolator(.9f)
            addUpdateListener{held=it.animatedValue as Float;invalidate()}
            start()
        }
    }
    private var startX=0f
    private var startY=0f
    private val slop=android.view.ViewConfiguration.get(context).scaledTouchSlop
    override fun onTouchEvent(event:MotionEvent):Boolean{
        if(event.actionMasked==MotionEvent.ACTION_DOWN){startX=event.x;startY=event.y}
        if(event.actionMasked==MotionEvent.ACTION_MOVE && isEnabled){
            val dx=kotlin.math.abs(event.x-startX)
            if(dx>slop && dx>kotlin.math.abs(event.y-startY))parent?.requestDisallowInterceptTouchEvent(true)
        }
        val handled=super.onTouchEvent(event)
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN->if(handled && isEnabled)animateHeld(1f)
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{parent?.requestDisallowInterceptTouchEvent(false);animateHeld(0f)}
        }
        return handled
    }
    override fun onDraw(c:Canvas){
        // Native drawables are transparent; superclass retains state and focus.
        super.onDraw(c)
        val left=paddingLeft.toFloat()
        val right=(width-paddingRight).toFloat()
        if(right<=left || height<=0)return
        val y=height*.5f
        val fraction=if(max>min)(progress-min).toFloat()/(max-min) else 0f
        val rtl=layoutDirection==View.LAYOUT_DIRECTION_RTL
        val x=left+(right-left)*(if(rtl)1f-fraction else fraction).coerceIn(0f,1f)
        val motion=held.coerceIn(0f,1.1f)
        val half=px(4f+2f*motion)
        track.set(left,y-half,right,y+half)
        paint.shader=null;paint.style=Paint.Style.FILL;paint.color=0xff343e51.toInt()
        c.drawRoundRect(track,half,half,paint)
        val shader=if(hueTrack)spectrum else accent
        matrix.setScale(right-left,1f);matrix.postTranslate(left,0f);shader.setLocalMatrix(matrix)
        paint.shader=shader;paint.alpha=255
        if(hueTrack)c.drawRoundRect(track,half,half,paint)
        else if(fraction>0f){
            active.set(if(rtl)x else left,track.top,if(rtl)right else x,track.bottom)
            val rad=min(half,active.width()*.5f)
            c.drawRoundRect(active,rad,rad,paint)
        }
        paint.shader=null
        // The lens widens as it is pressed, while keeping the real native thumb
        // center and range. The bright bevel follows the same animated geometry.
        val hw=px(17f+6.5f*motion)
        val hh=min(px(12f+4.5f*motion),(height*.5f-px(1f)).coerceAtLeast(1f))
        knob.set(x-hw,y-hh,x+hw,y+hh)
        val radius=hh
        paint.color=Color.argb((45+18*held).toInt(),8,15,28)
        rim.set(knob);rim.offset(0f,px(1.6f))
        c.drawRoundRect(rim,radius,radius,paint)
        // Refract the slider's own colored gradient, then layer a clear
        // specular body. The GPU shader has the existing safe fallback.
        val source=if(hueTrack || !c.isHardwareAccelerated)null else glassTrack
        val drawn=try{
            source?.apply{
                setInputShader("colors",shader)
                setFloatUniform("geometry",left+half,right-half,y,half)
                setFloatUniform("direction",if(rtl)-1f else 1f)
                setFloatUniform("splitX",x)
            }
            lens.draw(c,knob,radius,source ?: shader,255,1f+.24f*motion,held=motion)
        }catch(_:RuntimeException){false}
        if(drawn){
            paint.style=Paint.Style.STROKE;paint.strokeWidth=px(.85f)
            paint.color=Color.argb((155+68*motion).toInt(),219,240,255)
            rim.set(knob);rim.inset(px(.55f),px(.55f))
            c.drawRoundRect(rim,radius,radius,paint)
            paint.style=Paint.Style.FILL
            return
        }
        paint.shader=null;paint.color=0xff7893b5.toInt();c.drawRoundRect(knob,radius,radius,paint)
        matrix.setScale(1f,knob.height());matrix.postTranslate(0f,knob.top)
        body.setLocalMatrix(matrix);paint.shader=body;paint.alpha=255
        c.drawRoundRect(knob,radius,radius,paint)
        bevel.setLocalMatrix(matrix);paint.shader=bevel;paint.style=Paint.Style.STROKE;paint.strokeWidth=px(.9f)
        rim.set(knob);rim.inset(px(.6f),px(.6f))
        c.drawRoundRect(rim,(radius-px(.6f)).coerceAtLeast(0f),(radius-px(.6f)).coerceAtLeast(0f),paint)
        paint.shader=null;paint.style=Paint.Style.FILL
    }
    override fun onDetachedFromWindow(){
        holdAnim?.cancel();holdAnim=null;held=0f;targetHeld=0f
        super.onDetachedFromWindow()
    }
}
