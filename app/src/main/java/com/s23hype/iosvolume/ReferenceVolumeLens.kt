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
            uniform float tuningRefraction;
            uniform float tuningClarity;
            uniform float tuningDispersion;
            uniform float tuningDepth;
            uniform float adaptiveContrast;
            uniform float economy;
            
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
                // GlassLayer 1.3.0: circleMap over signed distance, with
                // the surface normal plus radial depth term. Use a broad
                // shoulder for the *filled lens*, rather than a thin rim.
                float band = clamp(1.0-dist/max(radius,1.0),0.0,1.0);
                float bend = circleMap(band);
                float2 direction = safeNormal(n+safeNormal(p)*0.42);
                float2 cap = (p-float2(h.x-radius,0.0))/max(radius,0.001);
                // The rounded leading end is a second optical surface:
                // a broad cap field, not a painted highlight. It bends real
                // scene pixels from beyond the visible fill even at rest.
                float capLength = length(cap);
                float capWeight = smoothstep(-0.56,0.20,cap.x)
                    * (1.0-smoothstep(0.96,1.10,capLength));
                float2 capNormal = safeNormal(cap+float2(0.16,0.0));
                float capSlope = smoothstep(0.10,0.60,capLength);
                float2 edgeShift = direction*radius*(2.30+0.22*energy)*bend;
                float2 capShift = capNormal*radius*(1.85+0.22*energy)*capSlope
                    + float2(flow*radius*0.12,0.0)*energy;
                // Mix rather than add, to keep sampling bounded and avoid
                // double displacement at the edge of the cap.
                float2 shift = mix(edgeShift,capShift,capWeight) * tuningRefraction * tuningDepth;
                float2 q = coord+shift;
                // Original GlassLayer chromatic displacement depends on
                // the normalized signed corner product. Keep the split small.
                float corner = (p.x/max(h.x,1.0))*(p.y/max(h.y,1.0));
                float2 split = shift*0.065*corner*tuningDispersion;
                float3 bent = economy>0.5 ? float3(sharp.eval(q).rgb) : spectral(q,split);
                // Five lightly filtered sharp samples retain scene edges but
                // avoid a harsh pixel-sharp cutout at the optical shoulder.
                float k = max(0.5,pixel*0.65);
                float3 detail = economy>0.5 ? bent : bent*0.72
                    + float3(sharp.eval(q+float2(k,0.0)).rgb)*0.07
                    + float3(sharp.eval(q-float2(k,0.0)).rgb)*0.07
                    + float3(sharp.eval(q+float2(0.0,k)).rgb)*0.07
                    + float3(sharp.eval(q-float2(0.0,k)).rgb)*0.07;
                // GlassBoard sharp/soft blending: soft center, clear cap and
                // lip. Keep the unwarped body stable instead of smearing it.
                float3 frost = float3(soft.eval(coord).rgb);
                float clearLip = max(smoothstep(0.28,0.92,band)*0.78,capWeight*0.97);
                float clarity = clamp(0.27*tuningClarity,0.0,0.90);
                float3 col = mix(frost,detail,clarity+(1.0-clarity)*clearLip);
                // Neutral smoke, no fixed white reflection patch. Its color
                // and position must be driven by the captured scene.
                float luma = dot(col,float3(0.2126,0.7152,0.0722));
                col = mix(float3(luma),col,0.76+0.24*clearLip);
                float adaptiveTint = mix(tint, max(tint,smoothstep(0.45,0.90,luma)*0.32),adaptiveContrast);
                col = mix(col,float3(0.21,0.21,0.22),clamp(adaptiveTint*(1.0-clearLip*0.94),0.0,0.55));
                float3 contrasted = clamp((col-float3(0.5))*(1.0+0.09*clearLip)+float3(0.5),0.0,1.0);
                col = mix(col,contrasted,clearLip);
                float rim = 1.0-smoothstep(0.2*pixel,1.15*pixel,dist);
                float wet = smoothstep(0.0,0.07,band)*(1.0-smoothstep(0.60,1.0,band));
                float light = clamp(dot(n,normalize(float2(-0.32,-0.95))),0.0,1.0);
                float bounce = clamp(dot(n,normalize(float2(0.45,0.88))),0.0,1.0);
                float spec = (rim*(0.065+0.20*light+0.10*bounce)+wet*0.035*light)*reflection;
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
             reflection:Float,tint:Float,refraction:Float=1f,clarity:Float=1f,dispersion:Float=1f,depth:Float=1f,adaptive:Boolean=false,eco:Boolean=false):Boolean{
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
            sh.setFloatUniform("tuningRefraction",refraction.coerceIn(0f,1.5f))
            sh.setFloatUniform("tuningClarity",clarity.coerceIn(0f,2f))
            sh.setFloatUniform("tuningDispersion",dispersion.coerceIn(0f,2f))
            sh.setFloatUniform("tuningDepth",depth.coerceIn(0f,1.5f))
            sh.setFloatUniform("adaptiveContrast",if(adaptive)1f else 0f)
            sh.setFloatUniform("economy",if(eco)1f else 0f)
            paint.color=Color.WHITE;paint.alpha=(visibility.coerceIn(0f,1f)*255f).toInt();paint.shader=sh
            c.drawRect(box,paint)
            status="Wide-cap GPU refraction drawn";true
        }catch(e:Throwable){
            disabled=true;status="GPU draw failed";Log.e("iOSVolume","Reference lens GPU draw failed",e);false
        }finally{paint.shader=null}
    }
}
