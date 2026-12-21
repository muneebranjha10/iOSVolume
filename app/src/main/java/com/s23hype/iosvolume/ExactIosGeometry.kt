package com.s23hype.iosvolume

import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Reference: cropped 480x720 recording, measured visible dimensions
 * normal 140x432, rail 24x421, held 175x505 px (approximate).
 * Use 46 dp as the compact normal width anchor; the crop does not establish the
 * source device density or absolute display position. Horizontal is a
 * rotated adaptation, not a measured landscape reference.
 */
internal object ExactIosGeometry {
    const val SLOT_SHORT=96f
    const val SLOT_LONG=220f
    const val NORMAL_WIDTH=46f
    const val NORMAL_LENGTH=143f
    const val THIN_WIDTH=8f
    const val THIN_LENGTH=139f
    const val HELD_WIDTH=58f
    const val HELD_LENGTH=167f
    const val RAIL_WIDTH=5f
    const val RAIL_LENGTH=139f
    const val GLASS_HELD_LENGTH=151f
    // The 1080 x 1920 Blue Glass render uses 4.44 * 1920 / 1204
    // pixels per model unit. Do not cap this at Android display density.
    const val VIDEO_WIDTH_FRACTION=0.30157f
    const val GLASS_SLOT_W=76f
    const val GLASS_SLOT_H=212f
    fun videoUnit(w:Float,h:Float,percent:Int):Float{
        val desired=w*VIDEO_WIDTH_FRACTION/NORMAL_WIDTH*(PanelSize.bound(percent)*.01f)
        return min(desired,h/GLASS_SLOT_H).coerceAtLeast(.001f)
    }
    fun portraitUnit(w:Float,h:Float)=min(w/GLASS_SLOT_W,h/GLASS_SLOT_H).coerceAtLeast(.001f)
    private fun mix(a:Float,b:Float,t:Float)=a+(b-a)*t
    fun shape(out:RectF,d:Float,slotW:Float,slotH:Float,horizontal:Boolean,right:Boolean,
              vertical:Float,expansion:Float,held:Float,visible:Float,stretch:Float,beta4:Boolean=false){
        val e=expansion.coerceIn(0f,1f)
        val h=held.coerceIn(0f,1f)*e
        val v=visible.coerceIn(0f,1f)
        val elastic=stretch.coerceIn(-1f,1f)
        if(beta4 && !horizontal){
            val unit=portraitUnit(slotW,slotH)
            val hold=held.coerceIn(0f,1.05f)*e
            val pull=abs(elastic)
            val w=(mix(RAIL_WIDTH,NORMAL_WIDTH,e)+3.2f*hold-pull*mix(1f,2f,e))*unit*mix(.91f,1f,v)
            val length=(mix(RAIL_LENGTH,NORMAL_LENGTH,e)+(GLASS_HELD_LENGTH-NORMAL_LENGTH)*hold+pull*mix(5f,6f,e))*unit*mix(.92f,1f,v)
            // Stretch mostly at the pulled end. Reserve space above the cap for the title.
            val centreY=max(slotH*.5f-elastic*7.5f*unit,length*.5f+19f*unit)
            val edge=mix(-w*.52f,(mix(8.8f,32f,e)+2.3f*hold)*unit,v)
            val cx=if(right)slotW-edge else edge
            out.set(cx-w*.5f,centreY-length*.5f,cx+w*.5f,centreY+length*.5f)
            return
        }
        val unit=min(d,min(slotW/(if(horizontal)SLOT_LONG else SLOT_SHORT),slotH/(if(horizontal)SLOT_SHORT else SLOT_LONG))).coerceAtLeast(.001f)
        val thickness=(mix(THIN_WIDTH,NORMAL_WIDTH,e)+(HELD_WIDTH-NORMAL_WIDTH)*h-abs(elastic)*mix(2.3f,1.2f,e))*unit*mix(.84f,1f,v)
        val length=(mix(THIN_LENGTH,NORMAL_LENGTH,e)+(HELD_LENGTH-NORMAL_LENGTH)*h+abs(elastic)*mix(9.6f,6.4f,e))*unit*mix(.78f,1f,v)
        val shortCenter=mix(8.8f,32.6f,e)+9.8f*h
        val along=(if(horizontal)slotW else slotH)*.5f + elastic*4f*unit
        if(horizontal){
            val near=(thickness*.5f+mix(.75f,8f,e)*unit).coerceAtMost(slotH*.5f)
            val rest=mix(near,slotH-near,vertical.coerceIn(0f,1f))
            val start=if(vertical>.5f)slotH+thickness*.52f else -thickness*.52f
            val cross=mix(start,rest,v)
            out.set(along-length*.5f,cross-thickness*.5f,along+length*.5f,cross+thickness*.5f)
        }else{
            val edge=mix(-thickness*.52f,shortCenter*unit,v)
            val cross=if(right)slotW-edge else edge
            out.set(cross-thickness*.5f,along-length*.5f,cross+thickness*.5f,along+length*.5f)
        }
    }
}
