package com.s23hype.iosvolume

import android.animation.ValueAnimator
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import kotlin.math.abs

/** Visual-only app interactions. The native widget retains all click, scroll,
 * keyboard and accessibility behavior; this listener never consumes events. */
internal object AppMotion {
    val enterCurve = PathInterpolator(.16f,.86f,.24f,1f)
    val exitCurve = PathInterpolator(.4f,0f,.8f,.6f)
    private val pressCurve = PathInterpolator(.2f,.7f,.25f,1f)
    private val releaseCurve = OvershootInterpolator(.75f)
    fun enabled() = ValueAnimator.areAnimatorsEnabled()

    fun press(view:View, scale:Float=.96f) {
        var downX=0f;var downY=0f;var held=false
        var pressAnimator:ObjectAnimator?=null
        fun scaleTo(v:View,to:Float,durationMs:Long,curve:android.animation.TimeInterpolator){
            pressAnimator?.cancel()
            pressAnimator=ObjectAnimator.ofPropertyValuesHolder(v,PropertyValuesHolder.ofFloat(View.SCALE_X,v.scaleX,to),PropertyValuesHolder.ofFloat(View.SCALE_Y,v.scaleY,to)).apply{
                duration=durationMs;interpolator=curve;start()
            }
        }
        val slop=ViewConfiguration.get(view.context).scaledTouchSlop
        fun reset(v:View,animate:Boolean){
            held=false;pressAnimator?.cancel();pressAnimator=null
            if(animate && enabled())scaleTo(v,1f,250L,releaseCurve)
            else {v.scaleX=1f;v.scaleY=1f}
        }
        view.setOnTouchListener{v,event->
            when(event.actionMasked){
                MotionEvent.ACTION_DOWN->{
                    downX=event.x;downY=event.y
                    if(v.isEnabled && enabled()){
                        held=true;scaleTo(v,scale,90L,pressCurve)
                    }else reset(v,false)
                }
                MotionEvent.ACTION_MOVE->if(held && (abs(event.x-downX)>slop || abs(event.y-downY)>slop))reset(v,true)
                MotionEvent.ACTION_POINTER_DOWN,MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_OUTSIDE->if(held)reset(v,true)
            }
            false
        }
        view.addOnAttachStateChangeListener(object:View.OnAttachStateChangeListener{
            override fun onViewAttachedToWindow(v:View){}
            override fun onViewDetachedFromWindow(v:View){reset(v,false)}
        })
    }
}
