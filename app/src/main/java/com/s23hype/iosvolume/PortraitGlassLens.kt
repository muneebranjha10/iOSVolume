package com.s23hype.iosvolume

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.util.Log

/**
 * One pass for the vertical HUD and the settings preview. Coordinates are in
 * canvas pixels. The child shader already maps those pixels into the crop.
 * Do not keep a second copy of the captured bitmap or its local matrix.
 */
internal class PortraitGlassLens {
    private val paint=Paint()
    private var effect:RuntimeShader?=null
    private var failed=false

    fun clear(){
        paint.shader=null
        effect=null
    }

    fun draw(c:Canvas,box:RectF,source:Shader?,cfg:VolumeSettings,volume:Float,
             expansion:Float,reveal:Float,held:Float,speaker:SpeakerGlyph,glyph:AudioGlyph):Boolean{
        if(failed || cfg.safeGlass || source==null || !c.isHardwareAccelerated || box.isEmpty)return false
        val progress=volume.coerceIn(0f,1f)
        // Let the lens leave the edge before fading the last sliver.
        val t=(reveal/.46f).coerceIn(0f,1f)
        val alpha=t*t*(3f-2f*t)
        val radius=box.width()*.469f
        try{
            val lens=effect ?: RuntimeShader(SOURCE).also{effect=it}
            lens.setInputShader("backdrop",source)
            lens.setFloatUniform("origin",box.left,box.top)
            lens.setFloatUniform("size",box.width(),box.height())
            lens.setFloatUniform("cornerRadii",radius,radius,radius,radius)
            lens.setFloatUniform("amount",cfg.refractionPercent.coerceIn(0,200)*.01f)
            lens.setFloatUniform("level",progress)
            lens.setFloatUniform("opacity",alpha)
            lens.setFloatUniform("held",held.coerceIn(0f,1f))
            lens.setFloatUniform("economy",if(cfg.extra(HudExtras.ECO))1f else 0f)
            paint.shader=lens
            c.drawRect(box.left-1f,box.top-1f,box.right+1f,box.bottom+1f,paint)
        }catch(e:RuntimeException){
            failed=true
            clear()
            Log.w("iOSVolume","Vertical glass unavailable, using existing material",e)
            return false
        }
        // Split the glyph on the same waterline as the shader. No threshold
        // change in color when the fill moves through the middle of the glyph.
        val q=((expansion-.35f)/.65f).coerceIn(0f,1f)
        if(q>0f && alpha>0f){
            val a=alpha*q*q*(3f-2f*q)
            val x=box.centerX()
            val y=box.bottom-box.height()*.16f
            val scale=box.width()*.0155f
            val line=box.bottom-box.height()*progress
            if(line>y-scale*15f){
                val save=c.save()
                c.clipRect(box.left,box.top,box.right,line)
                speaker.drawStyled(c,x,y,scale,progress,Color.argb((130*a).toInt(),246,244,242),glyph,true)
                c.restoreToCount(save)
            }
            if(line<y+scale*15f){
                val save=c.save()
                c.clipRect(box.left,line,box.right,box.bottom)
                speaker.drawStyled(c,x,y,scale,progress,Color.argb((112*a).toInt(),67,59,53),glyph,true)
                c.restoreToCount(save)
            }
        }
        return true
    }

    private companion object {
        // Glasmio 0.1.7, Copyright 2026 NEORUAA, Apache-2.0.
        // Adapted from GlassSdf.kt and NativeGlassRefraction.kt. Combined
        // kernels, canvas sampling, profile, volume composition and lighting
        // for iOSVolume. See assets/licenses/credits.txt.
        const val SOURCE="""
uniform shader backdrop;
uniform float2 origin;
uniform float amount;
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

float nativeGlassDisplacement(float signedDistance, float inverseHeight, float signedAmount) {
    float u = clamp(-signedDistance * inverseHeight, 0.0, 1.0);
    return signedAmount * (1.0 - clamp(sqrt(u * (2.0 - u)), 0.0, 1.0));
}

float3 nativeGlassStraightColor(half4 color) {
    float3 rgb = float3(color.rgb);
    rgb = float3(abs(rgb.r) < 0.000001 ? 0.0 : rgb.r,
        abs(rgb.g) < 0.000001 ? 0.0 : rgb.g, abs(rgb.b) < 0.000001 ? 0.0 : rgb.b);
    return rgb / max(float(color.a), 0.000001);
}
half4 nativeGlassAberrate(float2 coordinate, float2 delta, float radius) {
    float3 result = float3(0.0);
    float alpha = 0.0;
    for (int band = 0; band < 7; ++band) {
        float offset = (3.0 - float(band)) * (1.0 / 3.0);
        half4 sampleColor = nativeGlassSample(coordinate + delta * offset, radius);
        float3 s = nativeGlassStraightColor(sampleColor);
        float rw = max(1.0 - float(band) * (1.0 / 3.0), 0.0) * 0.5;
        float gw = max(1.0 - abs(float(band) - 3.0) * (1.0 / 3.0), 0.0) * (1.0 / 3.0);
        float bw = max(1.0 - float(6 - band) * (1.0 / 3.0), 0.0) * 0.5;
        result += float3(s.r * rw, s.g * gw, s.b * bw);
        alpha += float(sampleColor.a);
    }
    alpha /= 7.0;
    // Literal premultiplied-mode shuffle in aberrate_texture's AIR. Opaque sources keep alpha 1.
    return half4(result.r * alpha, result.g * alpha, result.b, alpha * alpha);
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
    float px = max(0.7, size.x / 110.0);
    float3 color = float3(1.0);
    if (filled < 1.0) {
        float r = size.x * 0.5;
        float bend = nativeGlassDisplacement(sd, 1.0 / max(0.85*r, 0.1), -1.10*r*amount);
        float2 uv = xy + n * bend;
        float dispersion = min(1.25*px, abs(bend)*0.014);
        float3 scene;
        if (economy > 0.5 || dispersion < 0.085)
            scene = float3(nativeGlassSample(uv, 0.0).rgb);
        else
            scene = float3(nativeGlassAberrate(uv, n*dispersion, 0.0).rgb);

        // A small cross filter is enough to tame jaggies in a folded letter.
        // Keep the zero-strength and efficient paths to one backdrop read.
        if (economy < 0.5 && amount > 0.0) {
            float2 a = float2(0.82*px, 0.0);
            float3 neighbors = float3(nativeGlassSample(uv+a,0.0).rgb + nativeGlassSample(uv-a,0.0).rgb
                + nativeGlassSample(uv+a.yx,0.0).rgb + nativeGlassSample(uv-a.yx,0.0).rgb);
            scene = scene * 0.32 + neighbors * 0.17;
        }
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
