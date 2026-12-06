package com.s23hype.iosvolume

import android.graphics.*
import android.util.Log
import kotlin.math.min

/**
 * Compact primary reference lens. GlassLayer 1.3.0's circleMap, rounded
 * box normal and seven spectral samples; GlassBoard's sharp/soft blending,
 * lip contrast and directional wet rim. Both inputs are the actual capture
 * textures with their local matrices set by CapsuleView. No synthetic shine
 * patch replaces the refracted scene. The original shaders remain fallbacks.
 */
internal class ReferenceVolumeLens(private val density:Float) {
    companion object {
        private const val AGSL = """
            uniform shader sharp;
            uniform shader soft;
            uniform float2 origin;
            uniform float2 size;
            uniform float radius;
            uniform float energy;
            uniform float flow;
            uniform float tint;
            uniform float reflection;
            uniform float pixel;
            
            float sdBox(float2 p, float2 halfSize, float r) {
                float2 q = abs(p) - halfSize + r;
                return length(max(q,0.0)) + min(max(q.x,q.y),0.0) - r;
            }
            float circleMap(float x) {
                float v = clamp(x,0.0,1.0);
                return 1.0 - sqrt(max(0.0,1.0-v*v));
            }
            float2 safeNormal(float2 v) { return v/max(length(v),0.001); }
            float3 spectral(float2 q, float2 split) {
                float3 r = float3(sharp.eval(q+split).rgb);
                float3 o = float3(sharp.eval(q+split*(2.0/3.0)).rgb);
                float3 y = float3(sharp.eval(q+split/3.0).rgb);
                float3 g = float3(sharp.eval(q).rgb);
                float3 c = float3(sharp.eval(q-split/3.0).rgb);
                float3 b = float3(sharp.eval(q-split*(2.0/3.0)).rgb);
                float3 v = float3(sharp.eval(q-split).rgb);
                return float3((r.r+o.r+y.r)/3.5+v.r/7.0,
                    o.g/7.0+(y.g+g.g+c.g)/3.5,(c.b+b.b+v.b)/3.0);
            }
            half4 main(float2 coord) {
                float2 h = size*0.5;
                float2 p = coord-origin-h;
                float d = sdBox(p,h,radius);
                float coverage = 1.0-smoothstep(-0.65,0.65,d);
                if (coverage<=0.0) return half4(0.0);
                float dist = max(-d,0.0);
                float2 n = safeNormal(float2(
                    sdBox(p+float2(0.7,0.0),h,radius)-sdBox(p-float2(0.7,0.0),h,radius),
                    sdBox(p+float2(0.0,0.7),h,radius)-sdBox(p-float2(0.0,0.7),h,radius)));
                float band = clamp(1.0-dist/max(radius*0.95,1.0),0.0,1.0);
                // Broaden the source circle-map displacement across the curved shoulder.
                float bend = 0.62*circleMap(band)+0.38*band*band;
                float2 direction = safeNormal(n+safeNormal(p)*0.32);
                float2 cap = p-float2(h.x-radius,0.0);
                float capWeight = (1.0-smoothstep(0.10,1.25,length(cap)/max(radius,1.0)))
                    * smoothstep(-0.1,0.78,p.x/max(h.x,1.0));
                float2 capNormal = safeNormal(cap+float2(radius*0.12,-radius*0.18));
                // Sample beyond the filled region, including background just above
                // the track. Only the *output* is clipped to the volume fraction.
                float2 shift = direction*radius*(2.35+0.35*energy)*bend
                    + capNormal*radius*0.65*capWeight
                    + float2(flow*radius*0.12,0.0)*capWeight*energy;
                float2 q = coord+shift;
                float splitAmount = radius*0.075*band*clamp(abs(n.x*n.y)*2.0,0.15,1.0);
                float3 bent = spectral(q,direction*splitAmount);
                float3 frost = float3(soft.eval(q).rgb);
                float clearLip = clamp(band*0.9+capWeight*0.95,0.0,1.0);
                float3 col = mix(bent,frost,0.73*(1.0-clearLip));
                // Keep a subtle smoky body like the reference, with a clear optical edge.
                col = mix(col,float3(0.18,0.18,0.19),clamp(tint*(1.0-clearLip*0.86),0.0,0.55));
                float3 contrasted = clamp((col-float3(0.5))*(1.0+0.14*clearLip)+float3(0.5),0.0,1.0);
                col = mix(col,contrasted,clearLip);
                float rim = 1.0-smoothstep(0.2*pixel,1.15*pixel,dist);
                float wet = smoothstep(0.0,0.07,band)*(1.0-smoothstep(0.60,1.0,band));
                float light = clamp(dot(n,normalize(float2(-0.32,-0.95))),0.0,1.0);
                float bounce = clamp(dot(n,normalize(float2(0.45,0.88))),0.0,1.0);
                float spec = (rim*(0.12+0.32*light+0.16*bounce)+wet*0.055*light)*reflection;
                col = clamp(col+float3(spec)-float3(wet*0.045*bounce),0.0,1.0);
                return half4(half3(col*coverage),half(coverage));
            }
        """
    }
    private val shader by lazy {
        runCatching { RuntimeShader(AGSL) }
            .onFailure { Log.e("iOSVolume","Reference lens AGSL compile failed",it) }.getOrNull()
    }
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    var status="Not drawn"
        private set
    private var disabled=false
    fun draw(c:Canvas,box:RectF,sharp:Shader,soft:Shader,visibility:Float,energy:Float,flow:Float,
             reflection:Float,tint:Float):Boolean{
        if(!c.isHardwareAccelerated){status="Software Canvas";return false}
        if(disabled){status="GPU draw failed";return false}
        if(box.width()<=2f || box.height()<=2f){status="Lens too small";return false}
        val sh=shader ?: run { status="AGSL compile failed";return false }
        return try{
            sh.setInputShader("sharp",sharp);sh.setInputShader("soft",soft)
            sh.setFloatUniform("origin",box.left,box.top);sh.setFloatUniform("size",box.width(),box.height())
            sh.setFloatUniform("radius",min(box.width(),box.height())*.5f)
            sh.setFloatUniform("energy",energy.coerceIn(0f,1f));sh.setFloatUniform("flow",flow.coerceIn(-1f,1f))
            sh.setFloatUniform("reflection",reflection.coerceIn(0f,2f));sh.setFloatUniform("tint",tint.coerceIn(0f,.55f))
            sh.setFloatUniform("pixel",density.coerceAtLeast(.5f))
            paint.color=Color.WHITE;paint.alpha=(visibility.coerceIn(0f,1f)*255f).toInt();paint.shader=sh
            c.drawRect(box,paint)
            status="Primary GPU refraction drawn";true
        }catch(e:Throwable){
            disabled=true;status="GPU draw failed";Log.e("iOSVolume","Reference lens GPU draw failed",e);false
        }finally{paint.shader=null}
    }
}
