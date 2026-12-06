package com.s23hype.iosvolume

import android.graphics.*
import android.util.Log
import kotlin.math.min

/**
 * GlassBoard v1.1-beta6 PILL_LIQUID_GLASS_AGSL, supplied by the module author.
 * Original optical equations retained; sampling adapted to iOSVolume's already
 * mapped sharp/soft backdrop shaders. Reflection uniform added for user control.
 * No screen capture, permissions, or root process in this renderer.
 */
internal class GlassBoardPillOptics(private val density:Float) {
    companion object {
        private const val PILL_LIQUID_GLASS_AGSL = """
            uniform shader uSharpBackdrop;
            uniform shader uSoftBackdrop;
            uniform float2 uPillCenter;
            uniform float2 uPillHalf;




            uniform float uCornerRadius;
            uniform float uBodySoftness;
            uniform float uLiquidAmount;
            uniform float uRefraction;
            uniform float uDispersion;
            uniform float uDensity;
            uniform float uIsDark;
            uniform float4 uTint;

            uniform float uMorphEnergy;
            uniform float uReflection;
            uniform float uLensMode;
            uniform float uFlow;

            float sdRoundBox(float2 p, float2 b, float r) {
                float2 q = abs(p) - b + r;
                return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
            }

            float3 sampleSharp(float2 boardPos) {
                return float3(uSharpBackdrop.eval(boardPos).rgb);
            }

            float3 sampleSoft(float2 boardPos) {
                return float3(uSoftBackdrop.eval(boardPos).rgb);
            }

            half4 main(float2 fragCoord) {
                float2 halfBox = max(uPillHalf, float2(2.0, 2.0));
                float2 p = fragCoord - uPillCenter;
                float r = min(uCornerRadius, min(halfBox.x, halfBox.y));
                float d = sdRoundBox(p, halfBox, r);
                if (d > 1.0) {
                    return half4(0.0);
                }

                float insideAA = smoothstep(0.75, -0.75, d);
                float distIn = max(-d, 0.0);

                float gx = sdRoundBox(p + float2(1.0, 0.0), halfBox, r)
                         - sdRoundBox(p - float2(1.0, 0.0), halfBox, r);
                float gy = sdRoundBox(p + float2(0.0, 1.0), halfBox, r)
                         - sdRoundBox(p - float2(0.0, 1.0), halfBox, r);
                float2 grad = float2(gx, gy);
                float gLen = length(grad);
                float2 n2 = (gLen > 0.0001) ? (grad / gLen) : float2(0.0, -1.0);

                float energy = clamp(uMorphEnergy, 0.0, 1.0);
                float minHalf = min(halfBox.x, halfBox.y);
                float baseBevel = clamp(minHalf * 0.50, 3.5 * uDensity, 10.5 * uDensity);
                float bevelW = mix(max(baseBevel,minHalf * 0.56), max(baseBevel, minHalf * 0.90), energy * 0.85);
                float t = clamp(distIn / bevelW, 0.0, 1.0);
                float band = 1.0 - t;

                float liq = max(clamp(uLiquidAmount, 0.0, 1.0), energy * 0.92);
                float refAmt = max(clamp(uRefraction, 0.0, 1.0), energy * 0.85);
                float domeSlope = pow(band, 1.45) / sqrt(t * (2.0 - t) + 0.14);
                float domeNorm = clamp(domeSlope * 0.3742, 0.0, 1.0);
                float dispMag = bevelW * (1.25 + 0.85 * refAmt + 0.55 * energy) * (0.45 + 0.55 * liq) * domeNorm;

                // Moving glass meniscus magnifies and bends the *actual* scene.
                // The warp is continuous in the interior, not a painted white fill.
                float front = smoothstep(0.10, 0.96, p.x / max(halfBox.x, 1.0));
                float capRadius = max(1.0, min(halfBox.x, halfBox.y));
                float2 capCenter = float2(halfBox.x - capRadius, 0.0);
                float2 capVector = p - capCenter;
                float capDistance = length(capVector) / capRadius;
                float capWeight = (1.0 - smoothstep(0.12, 1.15, capDistance)) * front;
                float2 magnify = capVector * capWeight * (0.32 + energy * 0.26);
                float2 dragWarp = float2(uFlow * capRadius * 0.24, -p.y * 0.10) * capWeight * energy;
                float2 boardPos = fragCoord - n2 * dispMag - uLensMode * (magnify + dragWarp);
                float3 sharpRgb = sampleSharp(boardPos);

                float dispAmt = max(clamp(uDispersion, 0.0, 1.0) * (0.35 + 0.65 * liq), energy * 0.68);
                float lensArc = sin(3.14159265 * t);
                if (lensArc > 0.04 && dispAmt > 0.01) {
                    float split = min(bevelW * 0.22, (4.2 + 2.2 * energy) * uDensity) * dispAmt * lensArc;
                    if (split > 0.25) {
                        float2 sv = n2 * split;
                        sharpRgb.r = mix(sharpRgb.r, sampleSharp(boardPos - sv).r, 0.62 * lensArc);
                        sharpRgb.b = mix(sharpRgb.b, sampleSharp(boardPos + sv).b, 0.62 * lensArc);
                    }
                }

                float frostMask = smoothstep(0.18, 0.78, t) * (1.0 - uLensMode * capWeight * 0.72);
                float softness = clamp(uBodySoftness, 0.0, 1.0) * (1.0 - 0.25 * energy);
                float3 col = (softness > 0.01)
                    ? mix(sharpRgb, sampleSoft(boardPos), softness * frostMask)
                    : sharpRgb;

                float luma = dot(col, float3(0.2126, 0.7152, 0.0722));
                col = clamp(mix(float3(luma), col, 1.18 + 0.22 * energy), 0.0, 1.0);

                float pillTintA = mix(0.20, 0.28, uIsDark) * (0.55 + 0.45 * frostMask) * (1.0 - 0.35 * energy);
                float3 pillTintRgb = mix(float3(1.0, 1.0, 1.0), uTint.rgb, 0.45);
                if (uIsDark > 0.5) {
                    col = mix(col, mix(float3(0.10, 0.11, 0.15), uTint.rgb, 0.40), pillTintA);
                } else {
                    col = mix(col, pillTintRgb, pillTintA);
                }

                float depthTrough = smoothstep(0.10, 0.34, t) * (1.0 - smoothstep(0.38, 0.85, t));
                col = col * (1.0 - depthTrough * mix(0.12, 0.16, uIsDark));

                float topGlow = clamp((0.5 - p.y / max(halfBox.y * 2.0, 1.0)), 0.0, 1.0);
                col = clamp(col + float3(pow(topGlow, 2.0) * (mix(0.12, 0.08, uIsDark) + 0.06 * energy)), 0.0, 1.0);

                float rimW = max((1.45 + 0.55 * energy) * uDensity, 1.4);
                float rimLine = smoothstep(rimW, 0.0, distIn);
                float innerSpec = smoothstep(rimW * 2.8, 0.0, distIn) * (0.26 + 0.16 * energy);
                float diag1 = pow(clamp(dot(n2, normalize(float2(-0.62, -0.78))), 0.0, 1.0), 1.45);
                float diag2 = pow(clamp(dot(n2, normalize(float2(0.62, 0.78))), 0.0, 1.0), 1.65);
                float rimSpec = (0.24 + 0.88 * diag1 + 0.62 * diag2 + 0.35 * energy) * mix(0.88, 0.72, uIsDark);
                float specAdd = (rimLine * 0.92 + innerSpec) * rimSpec * uReflection;
                float capSpec = uLensMode * front * pow(clamp(dot(n2,normalize(float2(0.65,-0.76))),0.0,1.0),3.0) * smoothstep(rimW*3.0,0.0,distIn);
                col = clamp(col + float3(capSpec*(0.16+0.12*energy)*uReflection),0.0,1.0);
                col = clamp(col + float3(specAdd * 0.96, specAdd * 0.99, specAdd * 1.04), 0.0, 1.0);

                float outerEdge = smoothstep(max(1.0 * uDensity, 1.0), 0.0, distIn);
                if (uIsDark < 0.5) {
                    col = col * (1.0 - outerEdge * 0.08 * (1.0 - diag1));
                }

                float3 premul = clamp(col, 0.0, 1.0) * insideAA;
                return half4(half3(premul), half(insideAA));
            }
        """
    }
    private val shader by lazy {
        runCatching { RuntimeShader(PILL_LIQUID_GLASS_AGSL) }
            .onFailure { Log.w("iOSVolume","GlassBoard pill shader unavailable",it) }.getOrNull()
    }
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var failed=false
    fun draw(c:Canvas,box:RectF,sharp:Shader?,soft:Shader?,alpha:Float,softness:Float,
             liquid:Float,refraction:Float,dispersion:Float,reflection:Float,energy:Float,tint:Int,lensMode:Float=0f,flow:Float=0f):Boolean {
        if(failed || !c.isHardwareAccelerated || box.width()<2f || box.height()<2f || sharp==null)return false
        val sh=shader ?: return false
        return try{
            sh.setInputShader("uSharpBackdrop",sharp)
            sh.setInputShader("uSoftBackdrop",soft ?: sharp)
            sh.setFloatUniform("uPillCenter",box.centerX(),box.centerY())
            sh.setFloatUniform("uPillHalf",box.width()*.5f,box.height()*.5f)
            sh.setFloatUniform("uCornerRadius",min(box.width(),box.height())*.5f)
            sh.setFloatUniform("uBodySoftness",softness.coerceIn(0f,1f))
            sh.setFloatUniform("uLiquidAmount",liquid.coerceIn(0f,1f))
            sh.setFloatUniform("uRefraction",refraction.coerceIn(0f,1f))
            sh.setFloatUniform("uDispersion",dispersion.coerceIn(0f,1f))
            sh.setFloatUniform("uDensity",min(density,box.height()/48f).coerceAtLeast(.2f))
            sh.setFloatUniform("uIsDark",1f)
            sh.setFloatUniform("uTint",Color.red(tint)/255f,Color.green(tint)/255f,Color.blue(tint)/255f,Color.alpha(tint)/255f)
            sh.setFloatUniform("uMorphEnergy",energy.coerceIn(0f,1f))
            sh.setFloatUniform("uReflection",reflection.coerceIn(0f,2f))
            sh.setFloatUniform("uLensMode",lensMode.coerceIn(0f,1f))
            sh.setFloatUniform("uFlow",flow.coerceIn(-1f,1f))
            paint.color=Color.WHITE;paint.alpha=(alpha.coerceIn(0f,1f)*255f).toInt();paint.shader=sh
            // SDF handles rounded edges and anti-aliasing; no separate fake rim.
            c.drawRect(box,paint)
            true
        }catch(e:Throwable){
            failed=true;Log.w("iOSVolume","GlassBoard pill fallback",e);false
        }finally{paint.shader=null}
    }
}
