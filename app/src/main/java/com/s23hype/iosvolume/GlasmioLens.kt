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

    // Level zero draws the identical clear chamber used by the portrait HUD.
    // Always sample in panel-local coordinates, then shade in canvas coordinates.
    private val finish by lazy { RuntimeShader(PortraitGlassLens.SOURCE) }
    fun draw(c:Canvas,box:RectF,radius:Float,input:Shader?,opacity:Int,strength:Float=1f,
             depth:Float=1f,spectral:Boolean=false,held:Float=0f,level:Float=0f,economy:Boolean=false):Boolean {
        if(disabled || input==null || !c.isHardwareAccelerated || box.isEmpty)return false
        return try{
            val r=radius.coerceIn(0f,min(box.width(),box.height())*.5f)
            val lens=finish
            lens.setInputShader("backdrop",bind(box,r,input,strength,depth,spectral))
            lens.setFloatUniform("origin",box.left,box.top)
            lens.setFloatUniform("size",box.width(),box.height())
            lens.setFloatUniform("cornerRadii",r,r,r,r)
            lens.setFloatUniform("level",level.coerceIn(0f,1f))
            lens.setFloatUniform("opacity",opacity.coerceIn(0,255)/255f)
            lens.setFloatUniform("held",held.coerceIn(0f,1f))
            lens.setFloatUniform("economy",if(economy)1f else 0f)
            p.shader=lens
            c.drawRect(box.left-1f,box.top-1f,box.right+1f,box.bottom+1f,p)
            true
        }catch(e:RuntimeException){
            disabled=true
            android.util.Log.w("iOSVolume","Glasmio fallback",e)
            false
        }finally{p.shader=null}
    }
    companion object {
        const val OFFSET="""uniform shader backdrop;
uniform float2 offset;
half4 main(float2 p){return backdrop.eval(p+offset);}"""
    }
}
