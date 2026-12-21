package com.s23hype.iosvolume

import android.graphics.*
import kotlin.math.min

/** Canvas adapter for Glasmio's local Compose layer. The source matrix stays
 * untouched: one child translates samples and the parent draws in local space. */
internal class GlasmioLens {
    private val source by lazy { RuntimeShader(OFFSET) }
    private val effect by lazy { RuntimeShader(GLASMIO_LENS) }
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private var disabled=false

    fun bind(box:RectF,radius:Float,input:Shader,strength:Float,depth:Float=1f,
             spectral:Boolean=false):Shader {
        val w=box.width()
        val h=box.height()
        val r=radius.coerceIn(0f,min(w,h)*.5f)
        val power=strength.coerceIn(0f,2f)
        source.setInputShader("backdrop",input)
        source.setFloatUniform("offset",box.left,box.top)
        effect.apply {
            setInputShader("content",source)
            setFloatUniform("size",w,h)
            setFloatUniform("cornerRadii",r,r,r,r)
            setFloatUniform("capturePadding",0f)
            setFloatUniform("height",r*.85f*depth.coerceIn(.1f,2f))
            setFloatUniform("amount",r*1.10f*power)
            setFloatUniform("outerHeight",r*.26f)
            setFloatUniform("outerAmount",r*.15f*power)
            setFloatUniform("refractionOpacity",.6f)
            setFloatUniform("refractionEdgeWidth",(r*.09f).coerceIn(1f,5f))
            setFloatUniform("depthEffect",if(depth>1f)1f else 0f)
            setFloatUniform("chromatic",if(spectral)1f else 0f)
        }
        return effect
    }

    fun draw(c:Canvas,box:RectF,radius:Float,input:Shader?,opacity:Int,strength:Float=1f,
             tint:Int=0,depth:Float=1f,spectral:Boolean=false,rim:Float=0f):Boolean {
        if(disabled || input==null || !c.isHardwareAccelerated || box.isEmpty)return false
        val save=c.save()
        return try{
            val w=box.width(); val h=box.height()
            val r=radius.coerceIn(0f,min(w,h)*.5f)
            val a=opacity.coerceIn(0,255)
            p.shader=bind(box,r,input,strength,depth,spectral)
            c.translate(box.left,box.top)
            p.style=Paint.Style.FILL;p.color=Color.WHITE;p.alpha=a
            c.drawRoundRect(0f,0f,w,h,r,r,p)
            p.shader=null
            if(Color.alpha(tint)>0){
                p.color=tint;p.alpha=Color.alpha(tint)*a/255
                c.drawRoundRect(0f,0f,w,h,r,r,p)
            }
            if(rim>0f){
                p.color=Color.WHITE;p.alpha=(a*.32f*rim).toInt().coerceIn(0,255)
                p.style=Paint.Style.STROKE;p.strokeWidth=(r*.025f).coerceIn(.8f,3f)
                val d=p.strokeWidth*.5f
                if(min(w,h)>2f*d)c.drawRoundRect(d,d,w-d,h-d,(r-d).coerceAtLeast(0f),(r-d).coerceAtLeast(0f),p)
            }
            true
        }catch(e:RuntimeException){
            disabled=true
            android.util.Log.w("iOSVolume","Glasmio fallback",e)
            false
        }finally{p.shader=null;c.restoreToCount(save)}
    }
    companion object {
        const val OFFSET="""uniform shader backdrop;
uniform float2 offset;
half4 main(float2 p){return backdrop.eval(p+offset);}"""
    }
}
