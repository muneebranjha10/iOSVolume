package com.s23hype.iosvolume

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.graphics.Shader

/**
 * One pass for the vertical HUD and the settings preview. Coordinates are in
 * canvas pixels. The child shader already maps those pixels into the crop.
 * Do not keep a second copy of the captured bitmap or its local matrix.
 */
internal class PortraitGlassLens {
    private val number=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{
        textAlign=android.graphics.Paint.Align.CENTER
        isFakeBoldText=true
    }
    private var lastNumber=-1
    private var digits=""
    private var nativeLens=GlasmioLens()
    fun clear(){nativeLens=GlasmioLens()}

    fun draw(c:Canvas,box:RectF,source:Shader?,cfg:VolumeSettings,volume:Float,
             expansion:Float,reveal:Float,held:Float,speaker:SpeakerGlyph,glyph:AudioGlyph):Boolean{
        if(cfg.safeGlass || source==null || !c.isHardwareAccelerated || box.isEmpty)return false
        val progress=volume.coerceIn(0f,1f)
        // Let the lens leave the edge before fading the last sliver.
        val t=(reveal/.46f).coerceIn(0f,1f)
        val alpha=t*t*(3f-2f*t)
        val radius=box.width()*.495f
        if(!nativeLens.draw(c,box,radius,source,(alpha*255f+.5f).toInt(),
                cfg.refractionPercent.coerceIn(0,200)*.01f,held=held,level=progress,
                economy=cfg.extra(HudExtras.ECO)))return false
        // Split the glyph on the same waterline as the shader. No threshold
        // change in color when the fill moves through the middle of the glyph.
        val q=((expansion-.35f)/.65f).coerceIn(0f,1f)
        if(q>0f && alpha>0f){
            val a=alpha*q*q*(3f-2f*q)
            val x=box.centerX()
            val y=box.bottom-box.width()*.51f
            val scale=box.width()*.0143f
            val line=box.bottom-box.height()*progress
            if(cfg.landscapeShowNumber && expansion>.85f){
                val value=(progress*100f+.5f).toInt()
                if(lastNumber!=value){lastNumber=value;digits=value.toString()}
                number.textSize=box.width()*.26f
                val cy=box.top+box.width()*.51f
                val baseline=cy-(number.ascent()+number.descent())*.5f
                val save=c.save()
                c.clipRect(box.left,box.top,box.right,line)
                number.color=Color.argb((245*a).toInt(),255,255,255)
                c.drawText(digits,x,baseline,number);c.restoreToCount(save)
                val filled=c.save()
                c.clipRect(box.left,line,box.right,box.bottom)
                number.color=Color.argb((220*a).toInt(),60,60,65)
                c.drawText(digits,x,baseline,number);c.restoreToCount(filled)
            }
            if(line>y-scale*15f){
                val save=c.save()
                c.clipRect(box.left,box.top,box.right,line)
                speaker.drawStyled(c,x,y,scale,progress,Color.argb((116*a).toInt(),246,244,242),glyph,true)
                c.restoreToCount(save)
            }
            if(line<y+scale*15f){
                val save=c.save()
                c.clipRect(box.left,line,box.right,box.bottom)
                speaker.drawStyled(c,x,y,scale,progress,Color.argb((158*a).toInt(),74,74,79),glyph,true)
                c.restoreToCount(save)
            }
        }
        return true
    }

    companion object {
        // Glasmio 0.1.7, Copyright 2026 NEORUAA, Apache-2.0.
        // Adapted from GlassSdf.kt and NativeGlassRefraction.kt. Combined
        // kernels, canvas sampling, profile, volume composition and lighting
        // for iOSVolume. See assets/licenses/credits.txt.
        const val SOURCE="""
uniform shader backdrop;
uniform float2 origin;

uniform float level;
uniform float opacity;
uniform float held;
uniform float economy;

half4 nativeGlassSample(float2 coord, float radius) {
    return backdrop.eval(coord);
}

float2 nativeGlassSafeNormal(float2 v) {
    return v / max(length(v), 0.000001);
}
uniform float2 size;
uniform float4 cornerRadii;
float nativeControlUniformRoundedDistance(float2 local, out float2 circle) {
    float2 extent = size * 0.5;
    float radius = max(cornerRadii.x, 0.001);

    float expandedRadius = radius * 1.5286649465560913;
    float2 curvature = clamp(2.8915570351735034 -
        1.4457785175867517 * (extent * 2.0) / expandedRadius, 0.0, 1.0);
    float baseRadius = mix(expandedRadius, radius, max(curvature.x, curvature.y));
    float2 edge = abs(local) - extent;
    circle = edge + baseRadius;
    float interior = min(max(circle.x, circle.y), 0.0);
    float2 z = max((edge + expandedRadius) / expandedRadius, 0.0);
    float largest = max(z.x, z.y);
    float t = largest > 0.0 ? clamp(min(z.x, z.y) / largest, 0.0, 1.0) : 0.0;
    float d = length(z);
    float polynomial = ((((-0.926054 * t + 3.15601) * t - 3.64122) * t +
        1.26803) * t + 0.268531) * t * t;
    float raw = d + 1.0 - 1.0 / (1.0 - polynomial * clamp(d, 0.0, 1.0));
    float alternate = 0.3458344340324402 +
        0.6541655659675598 * length(max(1.5286649465560913 * z - 0.528665, 0.0));
    float weight = clamp((z.y > z.x ? 1.0 : -1.0) * (t - 1.0) + 0.5, 0.0, 1.0);
    float corrected = mix(mix(raw, alternate, curvature.x), mix(raw, alternate, curvature.y), weight);
    float distance = interior + expandedRadius * float(half(corrected - 1.0));
    return distance;
}
float glassDistance(float2 p) {
    float2 circle;
    return nativeControlUniformRoundedDistance(p - size * 0.5, circle);
}
float3 glassField(float2 p, float normalMix) {
    float2 local = p - size * 0.5;
    float2 circle;
    float distance = nativeControlUniformRoundedDistance(local, circle);

    float2 positiveNormal = nativeGlassSafeNormal(max(circle, 0.0));
    if (positiveNormal.x + positiveNormal.y <= 0.0)
        positiveNormal = circle.x > circle.y ? float2(1.0, 0.0) : float2(0.0, 1.0);
    float2 normal = positiveNormal * float2(local.x < 0.0 ? -1.0 : 1.0, local.y < 0.0 ? -1.0 : 1.0);
    return float3(distance, nativeGlassSafeNormal(normal));
}

float easeRange(float lo, float hi, float x) {
    float t = clamp((x-lo)/(hi-lo),0.0,1.0);
    return t*t*(3.0-2.0*t);
}

// No second rounded-rectangle clip. The outline, lens normal and specular
// rim share a distance field even while the shoulder is changing shape.
half4 main(float2 xy) {
    float2 pos = xy - origin;
    float3 field = glassField(pos, 0.0);
    float sd = field.x;
    float edgeCoverage = clamp(0.5 - sd, 0.0, 1.0);
    if (edgeCoverage <= 0.0 || opacity <= 0.0) return half4(0.0);
    float waterline = (1.0-level)*size.y;
    float filled = level <= 0.0 ? 0.0 : (level >= 1.0 ? 1.0 :
        easeRange(-1.0,0.0,pos.y-waterline));
    // The white level is an opaque foreground. Neither its color nor its
    // opacity should sample the scene, even over saturated launcher icons.
    float coverage = edgeCoverage * mix(opacity,1.0,filled);
    float2 n = field.yz;
    float depth = max(-sd, 0.0);
    float px = max(0.7, min(size.x,size.y) / 110.0);
    float3 color = float3(1.0);
    if (filled < 1.0) {
        float3 scene = float3(nativeGlassSample(pos,0.0).rgb);
        scene = mix(scene,float3(dot(scene,float3(0.2126,0.7152,0.0722))),0.02*economy);
        // Keep text and small details legible through the body. Roll off the
        // brightest part of the backdrop and lift near-black backgrounds.
        float lum = dot(scene, float3(0.2126,0.7152,0.0722));
        float3 chroma = scene - lum;
        float mid = 1.0 - easeRange(0.04,0.42,abs(lum - 0.49));
        float3 body = 0.211 + 0.32*lum + chroma*(0.61 + 0.455*mid);
        body = body*(1.0-0.125*held);
        color = mix(body,float3(1.0),filled);
    }

    float cap = max(-n.y,0.0);
    float base = max(n.y,0.0);
    float rim = 1.0 - easeRange(0.25,2.1,depth/px);
    float glint = cap*cap + 0.76*base*base;
    float lip = 1.0 - easeRange(0.0,4.6,depth/px);
    color *= 1.0 - rim * (0.54-0.42*glint) * (1.0-0.59*filled);
    color += float3(1.0,0.94,0.83)*glint*(0.41*rim+0.12*lip)*(1.0-0.92*filled);
    color += 0.062 * lip * (1.0 - rim);
    return half4(clamp(color,0.0,1.0)*coverage,coverage);
}
"""
    }
}
