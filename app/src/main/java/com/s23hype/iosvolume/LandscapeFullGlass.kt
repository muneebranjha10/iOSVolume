package com.s23hype.iosvolume

import android.graphics.*
import android.util.Log
import kotlin.math.min

/** GlassBoard FULL_LIQUID_GLASS_AGSL from the supplied v1.1-beta6 source.
 * The keyboard-specific opening morph is disabled; the existing volume spring
 * supplies geometry and signed motion energy. Samples use the HUD's mapped
 * real backdrop textures, not an image painted into the fill. */
internal class LandscapeFullGlass(private val density:Float) {
    companion object {
        private const val FULL_LIQUID_GLASS_AGSL = """
            uniform shader uSharpBackdrop;
            uniform shader uSoftBackdrop;
            uniform float2 uSize;
            uniform float2 uOrigin;
            uniform float uEnergy;
            uniform float uFlow;


            uniform float uTopCorner;
            uniform float uBottomCorner;
            uniform float uBodySoftness;
            uniform float uBevelWidth;
            uniform float uLiquidAmount;
            uniform float uRefraction;
            uniform float uDispersion;
            uniform float uVibrancy;
            uniform float uEdgeStrength;
            uniform float uDensity;
            uniform float uHasBottom;
            uniform float uIsDark;
            uniform float4 uTint;

            uniform float uAnimActive;
            uniform float4 uDropRect;
            uniform float2 uDropRadii;
            uniform float uNeckK;
            uniform float uDropPhase;
            uniform float uAnimAnchorY;

            uniform float uAnimOutline;

            float sdRoundBox(float2 p, float2 b, float4 r) {
                r.xy = (p.x > 0.0) ? r.xy : r.zw;
                r.x  = (p.y > 0.0) ? r.x  : r.y;
                float2 q = abs(p) - b + r.x;
                return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r.x;
            }

            float smin(float a, float b, float k) {
                float h = clamp(0.5 + 0.5 * (b - a) / max(k, 0.0001), 0.0, 1.0);
                return mix(b, a, h) - k * h * (1.0 - h);
            }

            float sdDropShape(float2 coord) {
                float2 dc = uDropRect.xy;
                float2 dh = max(uDropRect.zw, float2(2.0, 2.0));
                float maxR = min(dh.x, dh.y);
                float tr = min(uDropRadii.x, maxR);
                float br = min(uDropRadii.y, maxR);
                float4 r4 = float4(br, tr, br, tr);
                float dDrop = sdRoundBox(coord - dc, dh, r4);

                if (uNeckK > 0.5) {
                    float dBezel = (uAnimAnchorY + 2.5 * uDensity) - coord.y;
                    return smin(dDrop, dBezel, uNeckK);
                }
                return dDrop;
            }

            float3 sampleSharp(float2 viewPos) {
                return float3(uSharpBackdrop.eval(viewPos + uOrigin).rgb);
            }

            float3 sampleSoft(float2 viewPos) {
                float2 pos = viewPos + uOrigin;
                float2 a = float2(0.65, 0.65) * uDensity;
                float3 c0 = float3(uSoftBackdrop.eval(pos).rgb);
                float3 c1 = float3(uSoftBackdrop.eval(pos + a).rgb);
                float3 c2 = float3(uSoftBackdrop.eval(pos - a).rgb);
                float3 c3 = float3(uSoftBackdrop.eval(pos + float2(a.x,-a.y)).rgb);
                float3 c4 = float3(uSoftBackdrop.eval(pos + float2(-a.x,a.y)).rgb);
                return c0 * 0.44 + (c1+c2+c3+c4)*0.14;
            }

            // GlassLayer 1.3.0's circleMap and seven spectral samples, adapted to
            // GlassBoard's sharp/soft inputs and the HUD's canvas coordinates.
            float circleMap(float x) {
                float v = clamp(x, 0.0, 1.0);
                return 1.0 - sqrt(max(0.0, 1.0 - v * v));
            }
            float3 spectralSample(float2 pos, float2 split) {
                float3 red = sampleSharp(pos + split);
                float3 orange = sampleSharp(pos + split * (2.0/3.0));
                float3 yellow = sampleSharp(pos + split / 3.0);
                float3 green = sampleSharp(pos);
                float3 cyan = sampleSharp(pos - split / 3.0);
                float3 blue = sampleSharp(pos - split * (2.0/3.0));
                float3 purple = sampleSharp(pos - split);
                return float3((red.r+orange.r+yellow.r)/3.5+purple.r/7.0,
                    orange.g/7.0+(yellow.g+green.g+cyan.g)/3.5,
                    (cyan.b+blue.b+purple.b)/3.0);
            }
            float3 applyVibrancy(float3 rgb, float amount) {
                float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));
                float boost = 1.0 + amount * 0.85 * (1.0 - smoothstep(0.75, 1.0, luma));
                return clamp(mix(float3(luma, luma, luma), rgb, boost), 0.0, 1.0);
            }

            half4 main(float2 canvasCoord) {
                float2 fragCoord = canvasCoord - uOrigin;
                if (uSize.x <= 2.0 || uSize.y <= 2.0) {
                    return half4(0.0);
                }

                float2 halfBox = uSize * 0.5;
                float2 p = fragCoord - halfBox;

                float maxR = min(halfBox.x, halfBox.y);
                float tR = min(uTopCorner, maxR);
                float bR = (uHasBottom > 0.5) ? min(uBottomCorner, maxR) : 0.0;
                float4 clipRadii = float4(bR, tR, bR, tR);

                float dClip = sdRoundBox(p, halfBox, clipRadii);
                if (dClip > 1.0) {
                    return half4(0.0);
                }

                bool animating = uAnimActive > 0.5;
                float dropPh = animating ? clamp(uDropPhase, 0.0, 1.0) : 0.0;
                float dShape = dClip;

                if (animating) {
                    if (fragCoord.y > uAnimAnchorY + 1.0) {
                        return half4(0.0);
                    }
                    float dAnim = sdDropShape(fragCoord);
                    dShape = max(dClip, dAnim);
                    if (dShape > 1.0) {
                        return half4(0.0);
                    }
                }

                float insideAA = smoothstep(0.75, -0.75, dShape);
                float distIn = max(-dShape, 0.0);

                float liqBase = clamp(uLiquidAmount, 0.0, 1.0);
                float liq = max(liqBase, dropPh * 0.96);
                float liqCurve = (liq > 0.001) ? pow(liq, 0.65) : 0.0;

                float scaledBevel = uBevelWidth * (1.42 + 0.58 * liq);
                float maxBevel = max(0.5, min(halfBox.x, halfBox.y) * (0.88 + 0.10 * uEnergy));
                float bevelW = clamp(scaledBevel, min(6.0 * uDensity, maxBevel), maxBevel);
                if (animating && dropPh > 0.01) {
                    float dropMinHalf = min(max(uDropRect.z, 4.0), max(uDropRect.w, 4.0));
                    bevelW = mix(bevelW, max(bevelW, dropMinHalf * 0.84), dropPh);
                }

                float softness = clamp(uBodySoftness, 0.0, 1.0) * (1.0 - 0.88 * dropPh);
                // The leading meniscus is a continuous lens even at zero motion.
                float capRadius = max(1.0, min(halfBox.x, halfBox.y));
                float2 capVector = p - float2(halfBox.x-capRadius,0.0);
                float front = smoothstep(0.02,0.9,p.x/max(halfBox.x,1.0));
                float capWeight = front*(1.0-smoothstep(0.12,1.18,length(capVector)/capRadius));
                float2 capWarp = capVector * capWeight * (0.55 + 0.22*uEnergy)
                    + float2(uFlow*capRadius*0.18,0.0)*capWeight*uEnergy;
                float2 bodyPos = fragCoord - capWarp;
                float3 col;
                float activeLip = 0.0;
                float edgeMask = 0.0;
                float band = 0.0;
                float tBevel = 1.0;
                float2 n2 = float2(0.0, -1.0);

                if (distIn >= bevelW || liq <= 0.001) {
                    col = (softness > 0.005)
                        ? mix(sampleSharp(bodyPos), sampleSoft(bodyPos), softness*(1.0-0.70*capWeight))
                        : sampleSharp(bodyPos);
                } else {
                    float t = clamp(distIn / bevelW, 0.0, 1.0);
                    tBevel = t;
                    band = 1.0 - t;

                    float gx;
                    float gy;
                    if (animating) {
                        gx = sdDropShape(fragCoord + float2(1.0, 0.0))
                           - sdDropShape(fragCoord - float2(1.0, 0.0));
                        gy = sdDropShape(fragCoord + float2(0.0, 1.0))
                           - sdDropShape(fragCoord - float2(0.0, 1.0));
                    } else {
                        float optTopR = min(max(tR * 1.85, bevelW * 2.15), maxR);
                        float optBotR = min(max(bR * 1.55, bevelW * 1.60), maxR);
                        float4 optRadii = float4(optBotR, optTopR, optBotR, optTopR);
                        gx = sdRoundBox(p + float2(1.5, 0.0), halfBox, optRadii)
                           - sdRoundBox(p - float2(1.5, 0.0), halfBox, optRadii);
                        gy = sdRoundBox(p + float2(0.0, 1.5), halfBox, optRadii)
                           - sdRoundBox(p - float2(0.0, 1.5), halfBox, optRadii);
                    }
                    float2 grad = float2(gx, gy);
                    float gLen = length(grad);
                    n2 = (gLen > 0.0001) ? (grad / gLen) : float2(0.0, -1.0);

                    float tbMask = smoothstep(0.10, 0.65, abs(n2.y));
                    edgeMask = mix(mix(0.62, 1.0, tbMask), 1.0, dropPh);

                    float refAmt = clamp(uRefraction, 0.0, 1.0);
                    float baseDrive = clamp(liqCurve * (0.58 + 0.42 * refAmt), 0.0, 1.0);
                    float drive = mix(baseDrive, max(baseDrive, 0.96), dropPh);
                    float domeSlope = pow(band, 1.45) / sqrt(t * (2.0 - t) + 0.12);
                    float domeNorm = clamp(domeSlope * 0.3464, 0.0, 1.0);
                    float dispMag = bevelW * ((2.65 + 0.85 * uEnergy) * drive) * domeNorm * edgeMask;

                    float xNorm = p.x / max(halfBox.x, 1.0);
                    float shoulderTiltX = (!animating) ? (xNorm * abs(xNorm) * 0.46 * abs(n2.y)) : 0.0;
                    float2 rawDir = float2(n2.x + shoulderTiltX, n2.y);
                    float rdLen = length(rawDir);
                    float2 dispDir = (rdLen > 0.0001) ? (rawDir / rdLen) : n2;

                    // Refract toward neighboring scene pixels at the leading
                    // meniscus, not just toward the darker center of the fill.
                    // GlassLayer's curved displacement stays active at rest.
                    float curved = circleMap(1.0 - t);
                    float radialLen = length(p);
                    float2 radial = radialLen > 0.001 ? p/radialLen : dispDir;
                    float2 depthDir = dispDir + radial * 0.36;
                    depthDir /= max(length(depthDir), 0.001);
                    float outward = curved * bevelW * (2.8 + 0.55 * uEnergy);
                    float capFacing = smoothstep(-0.15,0.65,dispDir.x) * front;
                    float2 lensPos = mix(bodyPos - dispDir * dispMag,
                        bodyPos + depthDir * outward, 0.58 + 0.42 * capFacing);

                    float rimClarity = max(smoothstep(0.0, 0.35, liq), dropPh);
                    float frostLayerMask = smoothstep(0.16, 0.72, t);
                    activeLip = (1.0 - frostLayerMask) * rimClarity;
                    float3 sharpLensRgb = sampleSharp(lensPos);

                    float dispAmt = max(clamp(uDispersion, 0.0, 1.0) * liqCurve, dropPh * 0.74);
                    float lensArc = sin(3.14159265 * t);
                    if (edgeMask > 0.02 && lensArc > 0.03 && dispAmt > 0.01) {
                        float cornerWeight = mix(
                            0.65 + 0.35 * clamp(abs(n2.x * n2.y) * 2.0, 0.0, 1.0),
                            1.0,
                            dropPh
                        );
                        float rawSplit = min(bevelW * 0.16, (8.8 + 2.5 * dropPh) * uDensity)
                                       * dispAmt * cornerWeight * lensArc * edgeMask;
                        if (rawSplit > 0.25) {
                            float2 splitVec = dispDir * rawSplit;
                            float3 spectrum = spectralSample(lensPos,splitVec);
                            float mixAmt = clamp(lensArc * edgeMask * (0.55 + 0.42 * liqCurve), 0.0, 0.97);
                            sharpLensRgb = mix(sharpLensRgb, spectrum, mixAmt);
                        }
                    }

                    if (softness > 0.005) {
                        float3 softRgb = sampleSoft(lensPos);
                        float bodyMix = softness * mix(1.0, frostLayerMask, rimClarity) * (1.0-0.70*capWeight);
                        col = mix(sharpLensRgb, softRgb, clamp(bodyMix, 0.0, 1.0));
                    } else {
                        col = sharpLensRgb;
                    }

                    if (activeLip > 0.02) {
                        float3 contrasted = clamp((col - float3(0.5)) * (1.0 + 0.14 * activeLip * liqCurve) + float3(0.5), 0.0, 1.0);
                        col = mix(col, contrasted, activeLip * 0.85);
                    }
                }

                float effVibrancy = clamp(uVibrancy * (0.50 + 1.05 * liq) + 0.35 * activeLip + 0.25 * dropPh, 0.0, 1.70);
                col = applyVibrancy(col, effVibrancy);

                float tintAlpha = clamp(uTint.a, 0.0, 1.0) * (1.0 - 0.62 * dropPh);
                float effTintA = tintAlpha * (1.0 - 0.56 * activeLip);
                float tintLum = dot(uTint.rgb, float3(0.299, 0.587, 0.114));
                if (tintLum > 0.65) {
                    float frostLift = effTintA * mix(0.42, 0.74, softness * (1.0 - 0.55 * activeLip));
                    float3 lifted = float3(1.0, 1.0, 1.0)
                                  - (float3(1.0, 1.0, 1.0) - col) * (float3(1.0, 1.0, 1.0) - uTint.rgb * frostLift);
                    float milkVeil = effTintA * mix(0.18, 0.40, softness * (1.0 - 0.55 * activeLip));
                    col = mix(lifted, uTint.rgb, clamp(milkVeil, 0.0, 0.92));
                } else {
                    col = mix(col, uTint.rgb, effTintA);
                }

                if (!animating && liqCurve > 0.02) {
                    float yGrad = clamp(1.0 - (fragCoord.y / max(uSize.y, 1.0)), 0.0, 1.0);
                    float paneSheen = pow(yGrad, 2.2) * mix(0.045, 0.028, uIsDark) * liqCurve;
                    col = clamp(col + float3(paneSheen * 0.92, paneSheen * 0.97, paneSheen * 1.05), 0.0, 1.0);

                    if (tBevel < 0.98) {
                        float curLuma = dot(col, float3(0.2126, 0.7152, 0.0722));
                        float isBottom = smoothstep(0.15, 0.85, n2.y);
                        float cornerBoost = 1.0 + 0.45 * clamp(abs(n2.x * n2.y) * 2.2, 0.0, 1.0);

                        float outerContact = smoothstep(max(2.0 * uDensity, 2.0), 0.0, distIn);
                        float brightBgMask = smoothstep(0.38, 0.88, curLuma);
                        float contactDark = outerContact * brightBgMask * (0.14 + 0.06 * isBottom) * liqCurve;
                        col = col * (1.0 - contactDark);

                        float depthTrough = smoothstep(0.08, 0.28, tBevel) * (1.0 - smoothstep(0.32, 0.74, tBevel));
                        float troughAmt = depthTrough * (0.105 + 0.075 * isBottom) * cornerBoost * liqCurve * edgeMask;
                        col = col * (1.0 - troughAmt);

                        float2 topLight = normalize(float2(-0.24, -0.97));
                        float topFacing = clamp(dot(n2, topLight), 0.0, 1.0);
                        float botBounce = clamp(dot(n2, float2(0.12, 0.99)), 0.0, 1.0);
                        float wetBand = smoothstep(0.24, 0.05, tBevel) * smoothstep(0.0, 0.04, tBevel);
                        float specGain = mix(0.28, 0.20, uIsDark)
                                       * (0.18 + topFacing * 0.82 + botBounce * 0.46)
                                       * cornerBoost * liqCurve * edgeMask;
                        float specVal = wetBand * specGain;
                        col = clamp(col + float3(specVal * 0.94, specVal * 0.98, specVal * 1.04), 0.0, 1.0);
                    }
                }

                if (animating && uAnimOutline > 0.005) {
                    float outW = max(2.2 * uDensity, 2.5);
                    float outerLine = smoothstep(outW, 0.0, distIn);
                    float innerGlow = smoothstep(outW * 3.4, 0.0, distIn) * 0.24;
                    float contrastBand = smoothstep(outW * 2.1, outW * 0.65, distIn) * (1.0 - outerLine) * 0.16 * uAnimOutline;
                    col = col * (1.0 - contrastBand);
                    float rimLit = (outerLine * 0.90 + innerGlow) * clamp(uAnimOutline, 0.0, 1.0);
                    col = clamp(col + float3(rimLit, rimLit, rimLit), 0.0, 1.0);
                } else if (uEdgeStrength > 0.005 && edgeMask > 0.01 && band > 0.005) {
                    float s = pow(clamp(uEdgeStrength, 0.0, 1.0), 0.72);
                    float2 lightDir = normalize(float2(-0.30, -0.95));
                    float light = clamp(dot(n2, lightDir), 0.0, 1.0);
                    float isBottom = smoothstep(0.1, 0.8, n2.y);

                    float rimW = max(1.5 * uDensity, 1.5);
                    float rimBand = smoothstep(rimW, 0.0, distIn);
                    float rimGain = mix(0.92, 0.72, uIsDark);
                    float topVsBot = mix(mix(1.0, 0.74, isBottom), 1.0, dropPh);

                    float lit = rimBand * (0.36 + 0.64 * light) * rimGain * s * edgeMask * topVsBot;
                    col = clamp(col + float3(lit, lit, lit), 0.0, 1.0);
                }

                float finalA = clamp(insideAA, 0.0, 1.0);
                float3 premul = clamp(col, 0.0, 1.0) * finalA;
                return half4(half3(premul), half(finalA));
            }

        """
    }
    private val shader by lazy {
        runCatching { RuntimeShader(FULL_LIQUID_GLASS_AGSL) }
            .onFailure{Log.w("iOSVolume","Full landscape glass shader compile failed",it)}.getOrNull()
    }
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var failed=false
    fun draw(c:Canvas,box:RectF,sharp:Shader,soft:Shader,vis:Float,
             energy:Float,flow:Float,reflection:Float,tintAlpha:Float):Boolean{
        if(failed || !c.isHardwareAccelerated || box.width()<=2f || box.height()<=2f)return false
        val sh=shader ?: return false
        return try{
            val d=min(density,box.height()/42f).coerceAtLeast(.2f)
            val rad=min(box.width(),box.height())*.5f
            sh.setInputShader("uSharpBackdrop",sharp);sh.setInputShader("uSoftBackdrop",soft)
            sh.setFloatUniform("uSize",box.width(),box.height())
            sh.setFloatUniform("uOrigin",box.left,box.top)
            sh.setFloatUniform("uEnergy",energy.coerceIn(0f,1f));sh.setFloatUniform("uFlow",flow.coerceIn(-1f,1f))
            sh.setFloatUniform("uTopCorner",rad);sh.setFloatUniform("uBottomCorner",rad)
            sh.setFloatUniform("uBodySoftness",.48f);sh.setFloatUniform("uBevelWidth",rad*.68f)
            sh.setFloatUniform("uLiquidAmount",1f);sh.setFloatUniform("uRefraction",1f)
            sh.setFloatUniform("uDispersion",.58f);sh.setFloatUniform("uVibrancy",.52f)
            sh.setFloatUniform("uEdgeStrength",reflection.coerceIn(0f,1f)*.68f)
            sh.setFloatUniform("uDensity",d);sh.setFloatUniform("uHasBottom",1f);sh.setFloatUniform("uIsDark",1f)
            sh.setFloatUniform("uTint",.23f,.23f,.24f,tintAlpha.coerceIn(0f,.65f))
            sh.setFloatUniform("uAnimActive",0f);sh.setFloatUniform("uDropRect",0f,0f,1f,1f)
            sh.setFloatUniform("uDropRadii",0f,0f);sh.setFloatUniform("uNeckK",0f)
            sh.setFloatUniform("uDropPhase",0f);sh.setFloatUniform("uAnimAnchorY",box.height());sh.setFloatUniform("uAnimOutline",0f)
            p.color=Color.WHITE;p.alpha=(vis.coerceIn(0f,1f)*255f).toInt();p.shader=sh
            c.drawRect(box,p);true
        }catch(e:Throwable){
            failed=true;Log.w("iOSVolume","Full landscape glass draw failed",e);false
        }finally{p.shader=null}
    }
}
