package com.s23hype.iosvolume
import android.graphics.*
import kotlin.math.*
internal object HudExtras {
    const val SPEAKER=1
    const val EDGE=2
    const val MUTE_MOTION=4
    const val ISLAND=8
    const val BLUETOOTH=16
    const val DOUBLE_TAP=32
    const val ADAPTIVE=64
    const val ECO=128
    const val ANIMATED=23
}
internal class VolumeDoubleTap {
    private var at=-1L
    private var x=0f
    private var y=0f
    fun reset(){at=-1L}
    fun tap(now:Long,px:Float,py:Float,slop:Float):Boolean{
        val hit=at>=0 && now-at in 40L..300L && hypot(px-x,py-y)<=slop
        if(hit)reset()else{at=now;x=px;y=py}
        return hit
    }
}
internal object MediaMuteMemory { var previous=0;var max=0 }
internal class IslandVolume {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val icon=SpeakerGlyph()
    private val rail=RectF()
    fun shape(out:RectF,slot:RectF,d:Float,vis:Float){
        val v=vis.coerceIn(0f,1f)
        val w=min(slot.width(),176f*d)*(.78f+.22f*v)
        val h=min(slot.height(),34f*d)*(.75f+.25f*v)
        val top=slot.top+5f*d-(1f-v)*h*.65f
        out.set(slot.centerX()-w/2f,top,slot.centerX()+w/2f,top+h)
    }
    private val lens=GlasmioLens()
    fun draw(c:Canvas,box:RectF,level:Float,vis:Float,glyph:AudioGlyph,animated:Boolean,source:Shader?){
        if(box.isEmpty)return
        val v=vis.coerceIn(0f,1f);val h=box.height();val radius=h*.5f
        p.style=Paint.Style.FILL;p.color=Color.argb((v*250f).toInt(),8,8,10)
        if(!lens.draw(c,box,radius,source,(v*255).toInt(),1f,0x990c1020.toInt(),rim=.6f))c.drawRoundRect(box,radius,radius,p)
        val white=Color.argb((v*255f).toInt(),250,250,252)
        icon.drawStyled(c,box.left+h*.55f,box.centerY(),h/42f*.74f,level,white,glyph,animated)
        rail.set(box.left+h*1.05f,box.centerY()-h*.10f,box.right-h*.45f,box.centerY()+h*.10f)
        if(rail.width()>0f){
            p.color=Color.argb((v*90f).toInt(),255,255,255);c.drawRoundRect(rail,rail.height()/2f,rail.height()/2f,p)
            rail.right=rail.left+rail.width()*level.coerceIn(0f,1f)
            if(rail.width()>0f){p.color=white;c.drawRoundRect(rail,min(rail.height(),rail.width())/2f,min(rail.height(),rail.width())/2f,p)}
        }
    }
}
