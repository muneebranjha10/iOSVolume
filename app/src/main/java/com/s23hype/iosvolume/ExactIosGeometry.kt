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
    // The Beta 4 crop measures about 79 x 244 at rest and 98 x 285
    // under the finger. Use the same dp anchor and fit the whole slot.
    fun portraitUnit(d:Float,w:Float,h:Float)=min(d,min(w/SLOT_SHORT,h/SLOT_LONG)).coerceAtLeast(.001f)
    private fun mix(a:Float,b:Float,t:Float)=a+(b-a)*t
    fun shape(out:RectF,d:Float,slotW:Float,slotH:Float,horizontal:Boolean,right:Boolean,
              vertical:Float,expansion:Float,held:Float,visible:Float,stretch:Float,beta4:Boolean=false){
        val e=expansion.coerceIn(0f,1f)
        val h=held.coerceIn(0f,1f)*e
        val v=visible.coerceIn(0f,1f)
        val elastic=stretch.coerceIn(-1f,1f)
        val unit=min(d,min(slotW/(if(horizontal)SLOT_LONG else SLOT_SHORT),slotH/(if(horizontal)SLOT_SHORT else SLOT_LONG))).coerceAtLeast(.001f)
        if(beta4 && !horizontal){
            val hold=held.coerceIn(0f,1.05f)*e
            val pull=abs(elastic)
            val w=(mix(THIN_WIDTH,NORMAL_WIDTH,e)+11.4f*hold-pull*mix(2f,3.8f,e))*unit*mix(.91f,1f,v)
            val length=(mix(THIN_LENGTH,NORMAL_LENGTH,e)+24f*hold+pull*mix(9f,11.5f,e))*unit*mix(.92f,1f,v)
            // Stretch mostly at the pulled end. Reserve space above the cap for the title.
            val centreY=max(slotH*.5f-elastic*7.5f*unit,length*.5f+19f*unit)
            val edge=mix(-w*.52f,(mix(8.8f,32f,e)+9.7f*hold)*unit,v)
            val cx=if(right)slotW-edge else edge
            out.set(cx-w*.5f,centreY-length*.5f,cx+w*.5f,centreY+length*.5f)
            return
        }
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
