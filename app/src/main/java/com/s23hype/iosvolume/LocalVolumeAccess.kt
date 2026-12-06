package com.s23hype.iosvolume

import android.media.AudioManager
import android.util.Log
import java.lang.reflect.Method

/**
 * One local audio scale per HUD session, shared by the capsule and mixer.
 * Samsung media fine indices are tenths of a normal stream index (typically
 * 0..150 rather than 0..15). Never feed a fine index into the coarse setter.
 * Hardware buttons remain OEM-owned: do not intercept or replay key events.
 */
internal class LocalVolumeAccess(private val audio:AudioManager) {
    internal data class Range(val min:Int,val max:Int,val fine:Boolean)
    private data class FineApi(val getter:Method,val setter:Method,val explicitDevice:Boolean) {
        fun read(audio:AudioManager,stream:Int):Int =
            (if(explicitDevice)getter.invoke(audio,stream,0) else getter.invoke(audio,stream)) as Int
        fun write(audio:AudioManager,stream:Int,index:Int){
            // Zero flags: no additional UI and no bypass of system volume policy.
            if(explicitDevice)setter.invoke(audio,stream,index,0,0)
            else setter.invoke(audio,stream,index,0)
        }
    }
    companion object {
        private val fineApis by lazy {
            val cls=AudioManager::class.java
            val intType=Int::class.javaPrimitiveType!!
            listOfNotNull(
                runCatching { FineApi(cls.getMethod("semGetFineVolume",intType),
                    cls.getMethod("semSetFineVolume",intType,intType,intType),false) }.getOrNull(),
                runCatching { FineApi(cls.getMethod("getFineVolume",intType,intType),
                    cls.getMethod("setFineVolume",intType,intType,intType,intType),true) }.getOrNull()
            )
        }
    }
    private var selectedFine:FineApi?=null
    private val ranges=mutableMapOf<Int,Range>()
    private var readWarning=false
    fun range(stream:Int):Range=ranges.getOrPut(stream){
        val max=audio.getStreamMaxVolume(stream).coerceAtLeast(1)
        val min=runCatching{audio.getStreamMinVolume(stream)}.getOrDefault(if(VolumeRoute.isCall(stream))1 else 0).coerceIn(0,max)
        if(stream==AudioManager.STREAM_MUSIC && max in 1..100){
            val fineMax=max*10
            val fineMin=min*10
            // Probe only reads, not writes. Do not select an unvalidated pair.
            for(api in fineApis){
                val level=runCatching{api.read(audio,stream)}.getOrNull()
                if(level!=null && level in fineMin..fineMax){
                    selectedFine=api
                    Log.i("iOSVolume","Samsung fine media volume active: $fineMin..$fineMax")
                    return@getOrPut Range(fineMin,fineMax,true)
                }
            }
            Log.i("iOSVolume","Fine media API unavailable; using native stream indices")
        }
        Range(min,max,false)
    }
    fun read(stream:Int):Int?=runCatching{
        val range=range(stream)
        val level=if(range.fine)checkNotNull(selectedFine).read(audio,stream) else audio.getStreamVolume(stream)
        check(level in range.min..range.max){"Volume index outside active scale"}
        level
    }.onFailure{
        if(!readWarning){readWarning=true;Log.w("iOSVolume","Volume read failed; retaining last confirmed level",it)}
    }.getOrNull()
    fun write(stream:Int,index:Int){
        val range=range(stream)
        val level=index.coerceIn(range.min,range.max)
        // If a fine write fails, retain the last real level. Do not silently round
        // to a coarse value: that can make low-volume listening much louder.
        if(range.fine)checkNotNull(selectedFine).write(audio,stream,level)
        else audio.setStreamVolume(stream,level,0)
    }
}
