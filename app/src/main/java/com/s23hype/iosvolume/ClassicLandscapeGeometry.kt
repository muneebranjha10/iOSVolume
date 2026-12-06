package com.s23hype.iosvolume

import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.max

/** Portrait capsule's geometry rotated into a left-filled horizontal capsule.
 * The view and optical shader stay upright, avoiding rotated screen samples.
 * No per-frame allocations. */
internal object ClassicLandscapeGeometry {
    private fun mix(a:Float,b:Float,t:Float)=a+(b-a)*t
    /** The rail approaches the real display edge; the full capsule retains
     * a small breathing gap. Bottom placement mirrors top placement. */
    fun edgeCenter(slotHeight:Float,thickness:Float,expansion:Float,vertical:Float,d:Float):Float{
        val gap=mix(.75f,8f,expansion.coerceIn(0f,1f))*d
        val near=(thickness*.5f+gap).coerceAtMost(slotHeight*.5f)
        return mix(near,slotHeight-near,vertical.coerceIn(0f,1f))
    }
    fun shape(out:RectF,d:Float,slotHeight:Float,level:Float,expansion:Float,visible:Float,stretch:Float,hold:Float,vertical:Float,compact:Boolean=false){
        val e=expansion.coerceIn(0f,1f)
        val v=visible.coerceIn(0f,1f)
        val p=level.coerceIn(0f,1f)
        val elastic=stretch.coerceIn(-1.12f,1.12f)
        val squeeze=hold.coerceIn(0f,1f)
        val thin=(if(compact)7.5f else 8f)-(if(compact)2.2f else 2.6f)*abs(elastic).coerceIn(0f,1f)
        val thickness=(mix(thin,if(compact)52f else 58f,e)-1.4f*abs(elastic)*e)*d*mix(.84f,1f,v)*(1f-.09f*squeeze)
        val base=mix(if(compact)118f+18f*p else 124f+20f*p,if(compact)154f+6f*p else 166f+7f*p,e)*d
        val strength=mix(1.65f,1f,e)
        val left=32f*d-max(-elastic,0f)*17f*d*strength
        val right=32f*d+base+max(elastic,0f)*17f*d*strength
        val length=(right-left)*mix(.64f,1f,v)*(1f-.045f*squeeze)
        val cx=(left+right)*.5f
        val rest=edgeCenter(slotHeight,thickness,e,vertical,d)
        val start=if(vertical>.5f)slotHeight+thickness*.52f else -thickness*.52f
        val cy=mix(start,rest,v)
        out.set(cx-length*.5f,cy-thickness*.5f,cx+length*.5f,cy+thickness*.5f)
    }
}

/** The normal horizontal capsule geometry, also used by the reference glass HUD. */
internal object HorizontalHudMotion {
    private fun mix(a:Float,b:Float,t:Float)=a+(b-a)*t
    fun shape(out:RectF,d:Float,slotWidth:Float,slotHeight:Float,progress:Float,expansion:Float,vis:Float,elastic:Float,hold:Float,anchorX:Float,anchorY:Float,exiting:Boolean,compact:Boolean){
        fun px(v:Float)=v*d
        val thinHeight=8f-2.6f*abs(elastic).coerceIn(0f,1f)
        val fullWidth=if(compact)156f else 170f
        val baseW=px(mix(if(compact)118f+18f*progress else 124f+20f*progress,fullWidth,expansion))
        val baseH=px(mix(thinHeight,if(compact)52f else 58f,expansion)-1.4f*abs(elastic)*expansion)
        val strength=mix(1.65f,1f,expansion)
        val w=baseW*mix(if(exiting).42f else .70f,1f,vis)
        val h=baseH*mix(if(exiting).46f else .78f,1f,vis)*(1f-.08f*hold.coerceIn(0f,1f))
        val rest=slotWidth/2f-(px(fullWidth)-baseW)/2f
        val travel=if(exiting)vis*vis*(3f-2f*vis) else vis
        val startX=if(anchorX<.25f)-w/2f else if(anchorX>.75f)slotWidth+w/2f else rest
        val cx=mix(startX,rest,travel)
        val cy=ClassicLandscapeGeometry.edgeCenter(slotHeight,h,expansion,anchorY,d)
        val left=(cx-w/2f-px(10f)*strength*max(-elastic,0f)*vis).coerceAtLeast(if(vis>.99f)0f else -slotWidth)
        val right=(cx+w/2f+px(10f)*strength*max(elastic,0f)*vis).coerceAtMost(if(vis>.99f)slotWidth else slotWidth*2f)
        out.set(left,cy-h/2f,right,cy+h/2f)
    }
}
