package com.s23hype.iosvolume

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri

internal object PanelSize {
    const val MIN=30
    const val DEFAULT=55
    const val MAX=115
    fun bound(percent:Int)=percent.coerceIn(MIN,MAX)
}

internal data class VolumeSettings(val right: Boolean = false, val height: Float = .24f, val cyan: Boolean = false, val motion: Int = 1, val thinFirst: Boolean = false, val appVolume:Boolean=false, val appPackages:Set<String> = emptySet(), val theme:Int=2, val volumeTheme:Int=-1, val mixerTheme:Int=1, val glassStrength:Int=0, val showMixerTabs:Boolean=true, val showSystemVolume:Boolean=true, val showSoundModes:Boolean=true, val mediaDuringCalls:Boolean=false, val horizontalBar:Boolean=false, val landscapeX:Float=-1f, val landscapeY:Float=0f, val matchMixer:Boolean=true, val refractionPercent:Int=100, val blurRadiusDp:Int=10, val liquidBlur:Boolean=false, val glowStyle:Int=0, val glowIntensity:Int=65, val fillColor:Int=0xfffafaf8.toInt(), val iconColor:Int=0, val glassTint:Int=0, val customGlow:Int=0, val safeGlass:Boolean=false, val reflectionPercent:Int=100, val rimPercent:Int=100, val depthPercent:Int=100, val tintPercent:Int=100, val lockscreenBar:Boolean=true, val keepFull:Boolean=false, val showPercent:Boolean=false, val hudDuration:Int=0, val stepHaptics:Boolean=false, val batteryGlass:Boolean=false, val portraitLandscape:Boolean=false, val compactSize:Boolean=false, val bodyRefraction:Boolean=false, val fluidMotion:Boolean=false, val holdExpand:Boolean=false, val volumeTitle:Boolean=false, val pressDepth:Boolean=false, val darkRim:Boolean=false, val portraitBarStyle:Int=0, val portraitX:Float=.5f, val portraitY:Float=0f, val customMotion:Boolean=false, val openSpeed:Int=100, val closeSpeed:Int=100, val expandSpeed:Int=100, val shrinkSpeed:Int=100, val fillSpeed:Int=100, val springDamping:Int=100, val stretchSpeed:Int=100, val stretchAmount:Int=100, val waveAmount:Int=100, val pressAmount:Int=100, val exactIosBar:Boolean=false, val exactMaterial:Int=0, val exactLandscapeMode:Boolean=false, val landscapeLiveBlur:Boolean=true, val landscapeLiquidFill:Boolean=true, val landscapeShowLabel:Boolean=false, val landscapeShowRouteButton:Boolean=true, val landscapeGlassIntensity:Int=100, val landscapeReflectionStrength:Int=100, val landscapeShowSpeaker:Boolean=false, val landscapeShowNumber:Boolean=false, val portraitExtras:Int=0, val landscapeExtras:Int=0, val landscapeRefraction:Int=100, val landscapeClarity:Int=100, val landscapeDispersion:Int=100, val landscapeDepth:Int=100, val portraitReference:Boolean=false, val portraitMaterial:Int=0, val portraitScale:Int=PanelSize.DEFAULT, @Transient val defaultPortrait:Boolean=false) {
    val sliderTheme:Int get()=if(volumeTheme in 0..2)volumeTheme else theme
    // Derived only by forDisplay. No saved switch can disable the default lens.
    val shapedBar:Boolean get()=defaultPortrait || exactIosBar
    val beta4Glass:Boolean get()=defaultPortrait || (exactIosBar && !horizontalBar && exactMaterial==0 && sliderTheme==2)
    val resolvedMixerTheme:Int get()=if(matchMixer)sliderTheme else mixerTheme
    val landscapePositionX:Float get()=if(landscapeX in 0f..1f)landscapeX else if(right)1f else 0f
    fun extra(flag:Int)=(portraitExtras and flag)!=0
    fun orientationExtras(landscape:Boolean)=if(landscape)landscapeExtras else portraitExtras
    fun withOrientationExtras(landscape:Boolean,flags:Int)=if(landscape)copy(landscapeExtras=flags and 255)else copy(portraitExtras=flags and 255)
    // Resolve a transient renderer configuration without modifying saved preferences.
    fun forDisplay(landscape:Boolean):VolumeSettings {
        // Older horizontal selections must never enter the portrait renderer,
        // even on the first frame with cached System UI preferences.
        val oriented=if(landscape)copy(defaultPortrait=false) else copy(
            horizontalBar=false,portraitLandscape=false,
            landscapeX=portraitX,landscapeY=portraitY,exactLandscapeMode=false,
            defaultPortrait=portraitBarStyle!=3,exactIosBar=false,exactMaterial=portraitMaterial)
        val resolved=oriented.copy(portraitExtras=if(landscape)landscapeExtras else portraitExtras and HudExtras.ISLAND.inv())
        if(resolved.extra(HudExtras.ISLAND))return resolved.copy(horizontalBar=true,portraitLandscape=false,defaultPortrait=false,
            exactLandscapeMode=false,exactIosBar=false,landscapeX=.5f,landscapeY=0f,keepFull=true,thinFirst=false,
            holdExpand=false,volumeTheme=resolved.sliderTheme,matchMixer=false,mixerTheme=resolved.resolvedMixerTheme,pressDepth=false)
        if(landscape && resolved.exactLandscapeMode)return resolved.copy(
            horizontalBar=true,portraitLandscape=false,exactIosBar=false,landscapeX=if(resolved.landscapeX<0f).5f else resolved.landscapeX,
            keepFull=true,thinFirst=false,holdExpand=false,volumeTheme=2,matchMixer=false,mixerTheme=resolved.resolvedMixerTheme,liquidBlur=false,
            landscapeShowSpeaker=true,fillColor=0xffffffff.toInt(),
            blurRadiusDp=resolved.blurRadiusDp,bodyRefraction=false)
        if(!resolved.shapedBar)return resolved
        // Reference profile is transient: never save these overrides to user preferences.
        val verticalGlass=resolved.defaultPortrait || (!resolved.horizontalBar && resolved.exactMaterial==0)
        return resolved.copy(volumeTheme=if(verticalGlass || resolved.exactMaterial==0)2 else 1,
            glassStrength=1,refractionPercent=if(verticalGlass)resolved.refractionPercent else 125,
            blurRadiusDp=8,liquidBlur=false,safeGlass=verticalGlass && resolved.safeGlass,
            batteryGlass=false,bodyRefraction=true,fluidMotion=true,holdExpand=true,
            volumeTitle=true,pressDepth=!verticalGlass,darkRim=true,compactSize=false,customMotion=false,
            keepFull=verticalGlass && resolved.keepFull,thinFirst=verticalGlass && resolved.thinFirst,motion=0,glowStyle=0,cyan=false,
            fillColor=if(verticalGlass)0xffffffff.toInt() else 0xfffaf8f3.toInt(),iconColor=0,glassTint=0,reflectionPercent=65,
            rimPercent=65,depthPercent=if(verticalGlass)100 else 110,tintPercent=100,showPercent=resolved.landscapeShowNumber)
    }
    fun motionFactor(value:Int):Float=if(customMotion)value/100f else 1f
    companion object {
        val URI: Uri = Uri.parse("content://com.s23hype.iosvolume.settings/position")
        private fun portraitStyle(value:Int)=if(value==3)3 else 0
        fun local(c: Context): VolumeSettings {
            val p = c.getSharedPreferences("appearance", Context.MODE_PRIVATE)
            // One-time transition. The previous shared profile stays available
            // in landscape. A later manual opt-out must survive every restart.
            if(!p.getBoolean("portraitGlassV142",false)){
                val remove=HudExtras.ISLAND or HudExtras.ECO or HudExtras.EDGE
                val first=p.edit().putBoolean("portraitGlassV142",true)
                    .putBoolean("portraitReference",false).putInt("portraitMaterial",0)
                    .putInt("portraitBarStyle",0).putInt("portraitScale",PanelSize.DEFAULT)
                    .putInt("portraitExtras",p.getInt("portraitExtras",0) and remove.inv())
                    .putInt("refractionPercent",100).putBoolean("safeGlass",false)
                if(p.getFloat("height",.24f)==.24f)first.putFloat("height",.48f)
                first.apply()
            }
            // Only replace the prior default on upgrade. Preserve customized
            // values and any later manual selection of 100%.
            if(!p.getBoolean("panelSizeV143",false)){
                val saved=p.getInt("portraitScale",PanelSize.DEFAULT)
                val size=if(saved==100)PanelSize.DEFAULT else PanelSize.bound(saved)
                p.edit().putInt("portraitScale",size).putBoolean("panelSizeV143",true).apply()
            }
            if(!p.getBoolean("glasmio145",false)){
                p.edit().putBoolean("glasmio145",true).putInt("theme",2).putInt("volumeTheme",2)
                    .putInt("mixerTheme",2).putBoolean("matchMixer",false)
                    .putBoolean("landscapeLiquidFill",true).putBoolean("landscapeLiveBlur",true)
                    .putBoolean("exactLandscapeMode",true).apply()
            }
            if(!p.getBoolean("clearGlass146",false)){
                p.edit().putBoolean("clearGlass146",true).putBoolean("liquidBlur",false).apply()
            }
            // Versions 1.1.5–1.1.8 forced route and number on and label off.
            // Start the newly independent controls with that visible appearance.
            if(!p.getBoolean("landscapeDecorationsV4",false))p.edit()
                .putBoolean("landscapeShowLabel",false).putBoolean("landscapeShowRouteButton",true)
                .putBoolean("landscapeShowNumber",false)
                .putBoolean("landscapeCleanV3",true).putBoolean("landscapeDecorationsV4",true).apply()
            val previous=p.getInt("portraitBarStyle",0)
            if(previous!=portraitStyle(previous))p.edit().putInt("portraitBarStyle",0).apply()
            return VolumeSettings(p.getBoolean("right",false),p.getFloat("height",.24f).coerceIn(0f,1f),p.getBoolean("cyan",false),p.getInt("motion",1).coerceIn(0,2),p.getBoolean("thinFirst",false),p.getBoolean("appVolume",false),p.getStringSet("appPackages",emptySet())?.toSet() ?: emptySet(),p.getInt("theme",2).coerceIn(0,2),p.getInt("volumeTheme",-1).coerceIn(-1,2),p.getInt("mixerTheme",1).coerceIn(0,2),p.getInt("glassStrength",0).coerceIn(0,1),p.getBoolean("showMixerTabs",true),p.getBoolean("showSystemVolume",true),p.getBoolean("showSoundModes",true),p.getBoolean("mediaDuringCalls",false),p.getBoolean("horizontalBar",false),p.getFloat("landscapeX",-1f).coerceIn(-1f,1f),p.getFloat("landscapeY",0f).coerceIn(0f,1f),p.getBoolean("matchMixer",true),p.getInt("refractionPercent",100).coerceIn(0,200),p.getInt("blurRadiusDp",10).coerceIn(0,40),p.getBoolean("liquidBlur",false),p.getInt("glowStyle",0).coerceIn(0,2),p.getInt("glowIntensity",65).coerceIn(0,100),p.getInt("fillColor",0xfffafaf8.toInt()),p.getInt("iconColor",0),p.getInt("glassTint",0),p.getInt("customGlow",0),p.getBoolean("safeGlass",false),p.getInt("reflectionPercent",100).coerceIn(0,200),p.getInt("rimPercent",100).coerceIn(0,200),p.getInt("depthPercent",100).coerceIn(0,200),p.getInt("tintPercent",100).coerceIn(0,200),p.getBoolean("lockscreenBar",true),p.getBoolean("keepFull",false),p.getBoolean("showPercent",false),p.getInt("hudDuration",0).coerceIn(0,2),p.getBoolean("stepHaptics",false),p.getBoolean("batteryGlass",false),p.getBoolean("portraitLandscape",false),p.getBoolean("compactSize",false),p.getBoolean("bodyRefraction",false),p.getBoolean("fluidMotion",false),p.getBoolean("holdExpand",false),p.getBoolean("volumeTitle",false),p.getBoolean("pressDepth",false),p.getBoolean("darkRim",false),portraitStyle(p.getInt("portraitBarStyle",0)),p.getFloat("portraitX",.5f).coerceIn(0f,1f),p.getFloat("portraitY",0f).coerceIn(0f,1f),p.getBoolean("customMotion",false),p.getInt("openSpeed",100).coerceIn(50,150),p.getInt("closeSpeed",100).coerceIn(50,150),p.getInt("expandSpeed",100).coerceIn(50,150),p.getInt("shrinkSpeed",100).coerceIn(50,150),p.getInt("fillSpeed",100).coerceIn(50,150),p.getInt("springDamping",100).coerceIn(75,130),p.getInt("stretchSpeed",100).coerceIn(50,150),p.getInt("stretchAmount",100).coerceIn(0,150),p.getInt("waveAmount",100).coerceIn(0,150),p.getInt("pressAmount",100).coerceIn(0,150),p.getBoolean("exactIosBar",false),p.getInt("exactMaterial",0).coerceIn(0,1),p.getBoolean("exactLandscapeMode",false),p.getBoolean("landscapeLiveBlur",true),p.getBoolean("landscapeLiquidFill",true),p.getBoolean("landscapeShowLabel",false),p.getBoolean("landscapeShowRouteButton",true),p.getInt("landscapeGlassIntensity",100).coerceIn(0,200),p.getInt("landscapeReflectionStrength",100).coerceIn(0,200),p.getBoolean("landscapeShowSpeaker",false),p.getBoolean("landscapeShowNumber",false),p.getInt("portraitExtras",0).coerceIn(0,255),p.getInt("landscapeExtras",0).coerceIn(0,255),p.getInt("landscapeRefraction",100).coerceIn(0,150),p.getInt("landscapeClarity",100).coerceIn(0,200),p.getInt("landscapeDispersion",100).coerceIn(0,200),p.getInt("landscapeDepth",100).coerceIn(0,150),p.getBoolean("portraitReference",false),p.getInt("portraitMaterial",0).coerceIn(0,1),PanelSize.bound(p.getInt("portraitScale",PanelSize.DEFAULT)))
        }
        fun read(c: Context, fallback:VolumeSettings=VolumeSettings()): VolumeSettings = try {
            c.contentResolver.query(URI,null,null,null,null)?.use {
                if (it.moveToFirst()) VolumeSettings(it.getInt(0)!=0,it.getFloat(1).coerceIn(0f,1f),it.getInt(2)!=0,if(it.columnCount>3)it.getInt(3).coerceIn(0,2) else 1,if(it.columnCount>4)it.getInt(4)!=0 else false,if(it.columnCount>5)it.getInt(5)!=0 else false,if(it.columnCount>6)it.getString(6).orEmpty().split(",").filter{p->p.isNotBlank()}.toSet() else emptySet(),if(it.columnCount>7)it.getInt(7).coerceIn(0,2) else 2,if(it.columnCount>8)it.getInt(8).coerceIn(-1,2) else -1,if(it.columnCount>9)it.getInt(9).coerceIn(0,2) else 1,if(it.columnCount>10)it.getInt(10).coerceIn(0,1) else 0,if(it.columnCount>11)it.getInt(11)!=0 else true,if(it.columnCount>12)it.getInt(12)!=0 else true,if(it.columnCount>13)it.getInt(13)!=0 else true,if(it.columnCount>14)it.getInt(14)!=0 else false,if(it.columnCount>15)it.getInt(15)!=0 else false,if(it.columnCount>16)it.getFloat(16).coerceIn(-1f,1f) else -1f,if(it.columnCount>17)it.getFloat(17).coerceIn(0f,1f) else 0f,if(it.columnCount>18)it.getInt(18)!=0 else true,if(it.columnCount>19)it.getInt(19).coerceIn(0,200) else 100,if(it.columnCount>20)it.getInt(20).coerceIn(0,40) else 10,if(it.columnCount>21)it.getInt(21)!=0 else false,if(it.columnCount>22)it.getInt(22).coerceIn(0,2) else 0,if(it.columnCount>23)it.getInt(23).coerceIn(0,100) else 65,if(it.columnCount>24)it.getInt(24) else 0xfffafaf8.toInt(),if(it.columnCount>25)it.getInt(25) else 0,if(it.columnCount>26)it.getInt(26) else 0,if(it.columnCount>27)it.getInt(27) else 0,if(it.columnCount>28)it.getInt(28)!=0 else false,if(it.columnCount>29)it.getInt(29).coerceIn(0,200) else 100,if(it.columnCount>30)it.getInt(30).coerceIn(0,200) else 100,if(it.columnCount>31)it.getInt(31).coerceIn(0,200) else 100,if(it.columnCount>32)it.getInt(32).coerceIn(0,200) else 100,if(it.columnCount>33)it.getInt(33)!=0 else true,if(it.columnCount>34)it.getInt(34)!=0 else false,if(it.columnCount>35)it.getInt(35)!=0 else false,if(it.columnCount>36)it.getInt(36).coerceIn(0,2) else 0,if(it.columnCount>37)it.getInt(37)!=0 else false,if(it.columnCount>38)it.getInt(38)!=0 else false,if(it.columnCount>39)it.getInt(39)!=0 else false,if(it.columnCount>40)it.getInt(40)!=0 else false,if(it.columnCount>41)it.getInt(41)!=0 else false,if(it.columnCount>42)it.getInt(42)!=0 else false,if(it.columnCount>43)it.getInt(43)!=0 else false,if(it.columnCount>44)it.getInt(44)!=0 else false,if(it.columnCount>45)it.getInt(45)!=0 else false,if(it.columnCount>46)it.getInt(46)!=0 else false,if(it.columnCount>47)portraitStyle(it.getInt(47)) else 0,if(it.columnCount>48)it.getFloat(48).coerceIn(0f,1f) else .5f,if(it.columnCount>49)it.getFloat(49).coerceIn(0f,1f) else 0f,if(it.columnCount>50)it.getInt(50)!=0 else false,if(it.columnCount>51)it.getInt(51).coerceIn(50,150) else 100,if(it.columnCount>52)it.getInt(52).coerceIn(50,150) else 100,if(it.columnCount>53)it.getInt(53).coerceIn(50,150) else 100,if(it.columnCount>54)it.getInt(54).coerceIn(50,150) else 100,if(it.columnCount>55)it.getInt(55).coerceIn(50,150) else 100,if(it.columnCount>56)it.getInt(56).coerceIn(75,130) else 100,if(it.columnCount>57)it.getInt(57).coerceIn(50,150) else 100,if(it.columnCount>58)it.getInt(58).coerceIn(0,150) else 100,if(it.columnCount>59)it.getInt(59).coerceIn(0,150) else 100,if(it.columnCount>60)it.getInt(60).coerceIn(0,150) else 100,if(it.columnCount>61)it.getInt(61)!=0 else false,if(it.columnCount>62)it.getInt(62).coerceIn(0,1) else 0,if(it.columnCount>63)it.getInt(63)!=0 else false,if(it.columnCount>64)it.getInt(64)!=0 else true,if(it.columnCount>65)it.getInt(65)!=0 else true,if(it.columnCount>66)it.getInt(66)!=0 else false,if(it.columnCount>67)it.getInt(67)!=0 else true,if(it.columnCount>68)it.getInt(68).coerceIn(0,200) else 100,if(it.columnCount>69)it.getInt(69).coerceIn(0,200) else 100,if(it.columnCount>70)it.getInt(70)!=0 else false,if(it.columnCount>71)it.getInt(71)!=0 else false,if(it.columnCount>72)it.getInt(72).coerceIn(0,255) else 0,if(it.columnCount>73)it.getInt(73).coerceIn(0,255) else 0,if(it.columnCount>74)it.getInt(74).coerceIn(0,150) else 100,if(it.columnCount>75)it.getInt(75).coerceIn(0,200) else 100,if(it.columnCount>76)it.getInt(76).coerceIn(0,200) else 100,if(it.columnCount>77)it.getInt(77).coerceIn(0,150) else 100,if(it.columnCount>78)it.getInt(78)!=0 else false,if(it.columnCount>79)it.getInt(79).coerceIn(0,1) else 0,if(it.columnCount>80)PanelSize.bound(it.getInt(80)) else PanelSize.DEFAULT) else fallback
            } ?: fallback
        } catch (e: Exception) { android.util.Log.w("iOSVolume","Settings unavailable",e); fallback }
        fun save(c: Context, s: VolumeSettings) {
            c.getSharedPreferences("appearance",Context.MODE_PRIVATE).edit().putBoolean("right",s.right).putFloat("height",s.height).putBoolean("cyan",s.cyan).putInt("motion",s.motion).putBoolean("thinFirst",s.thinFirst).putBoolean("appVolume",s.appVolume).putStringSet("appPackages",s.appPackages).putInt("theme",s.theme).putInt("volumeTheme",s.volumeTheme).putInt("mixerTheme",s.mixerTheme).putInt("glassStrength",s.glassStrength).putBoolean("showMixerTabs",s.showMixerTabs).putBoolean("showSystemVolume",s.showSystemVolume).putBoolean("showSoundModes",s.showSoundModes).putBoolean("mediaDuringCalls",s.mediaDuringCalls).putBoolean("horizontalBar",s.horizontalBar).putFloat("landscapeX",s.landscapeX).putFloat("landscapeY",s.landscapeY).putBoolean("matchMixer",s.matchMixer).putInt("refractionPercent",s.refractionPercent).putInt("blurRadiusDp",s.blurRadiusDp).putBoolean("liquidBlur",s.liquidBlur).putInt("glowStyle",s.glowStyle).putInt("glowIntensity",s.glowIntensity).putInt("fillColor",s.fillColor).putInt("iconColor",s.iconColor).putInt("glassTint",s.glassTint).putInt("customGlow",s.customGlow).putBoolean("safeGlass",s.safeGlass).putInt("reflectionPercent",s.reflectionPercent).putInt("rimPercent",s.rimPercent).putInt("depthPercent",s.depthPercent).putInt("tintPercent",s.tintPercent).putBoolean("lockscreenBar",s.lockscreenBar).putBoolean("keepFull",s.keepFull).putBoolean("showPercent",s.showPercent).putInt("hudDuration",s.hudDuration).putBoolean("stepHaptics",s.stepHaptics).putBoolean("batteryGlass",s.batteryGlass).putBoolean("portraitLandscape",s.portraitLandscape).putBoolean("compactSize",s.compactSize).putBoolean("bodyRefraction",s.bodyRefraction).putBoolean("fluidMotion",s.fluidMotion).putBoolean("holdExpand",s.holdExpand).putBoolean("volumeTitle",s.volumeTitle).putBoolean("pressDepth",s.pressDepth).putBoolean("darkRim",s.darkRim).putInt("portraitBarStyle",s.portraitBarStyle).putFloat("portraitX",s.portraitX).putFloat("portraitY",s.portraitY).putBoolean("customMotion",s.customMotion).putInt("openSpeed",s.openSpeed).putInt("closeSpeed",s.closeSpeed).putInt("expandSpeed",s.expandSpeed).putInt("shrinkSpeed",s.shrinkSpeed).putInt("fillSpeed",s.fillSpeed).putInt("springDamping",s.springDamping).putInt("stretchSpeed",s.stretchSpeed).putInt("stretchAmount",s.stretchAmount).putInt("waveAmount",s.waveAmount).putInt("pressAmount",s.pressAmount).putBoolean("exactIosBar",s.exactIosBar).putInt("exactMaterial",s.exactMaterial).putBoolean("exactLandscapeMode",s.exactLandscapeMode).putBoolean("landscapeLiveBlur",s.landscapeLiveBlur).putBoolean("landscapeLiquidFill",s.landscapeLiquidFill).putBoolean("landscapeShowLabel",s.landscapeShowLabel).putBoolean("landscapeShowRouteButton",s.landscapeShowRouteButton).putInt("landscapeGlassIntensity",s.landscapeGlassIntensity).putInt("landscapeReflectionStrength",s.landscapeReflectionStrength).putBoolean("landscapeShowSpeaker",s.landscapeShowSpeaker).putBoolean("landscapeShowNumber",s.landscapeShowNumber).putInt("portraitExtras",s.portraitExtras).putInt("landscapeExtras",s.landscapeExtras).putInt("landscapeRefraction",s.landscapeRefraction).putInt("landscapeClarity",s.landscapeClarity).putInt("landscapeDispersion",s.landscapeDispersion).putInt("landscapeDepth",s.landscapeDepth).putBoolean("portraitReference",s.portraitReference).putInt("portraitMaterial",s.portraitMaterial).putInt("portraitScale",s.portraitScale).apply()
            c.contentResolver.notifyChange(URI,null)
        }
    }
}
// Only non-sensitive appearance values are readable. External writes are never accepted.
class SettingsProvider : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        require(uri == VolumeSettings.URI)
        val s = VolumeSettings.local(requireNotNull(context))
        val uid=android.os.Binder.getCallingUid()
        val trusted=uid==android.os.Process.myUid() || requireNotNull(context).packageManager.getPackagesForUid(uid)?.contains("com.android.systemui")==true
        return MatrixCursor(arrayOf("right","height","cyan","motion","thinFirst","appVolume","appPackages","theme","volumeTheme","mixerTheme","glassStrength","showMixerTabs","showSystemVolume","showSoundModes","mediaDuringCalls","horizontalBar","landscapeX","landscapeY","matchMixer","refractionPercent","blurRadiusDp","liquidBlur","glowStyle","glowIntensity","fillColor","iconColor","glassTint","customGlow","safeGlass","reflectionPercent","rimPercent","depthPercent","tintPercent","lockscreenBar","keepFull","showPercent","hudDuration","stepHaptics","batteryGlass","portraitLandscape","compactSize","bodyRefraction","fluidMotion","holdExpand","volumeTitle","pressDepth","darkRim","portraitBarStyle","portraitX","portraitY","customMotion","openSpeed","closeSpeed","expandSpeed","shrinkSpeed","fillSpeed","springDamping","stretchSpeed","stretchAmount","waveAmount","pressAmount","exactIosBar","exactMaterial","exactLandscapeMode","landscapeLiveBlur","landscapeLiquidFill","landscapeShowLabel","landscapeShowRouteButton","landscapeGlassIntensity","landscapeReflectionStrength","landscapeShowSpeaker","landscapeShowNumber","portraitExtras","landscapeExtras","landscapeRefraction","landscapeClarity","landscapeDispersion","landscapeDepth","portraitReference","portraitMaterial","portraitScale")).apply {
            addRow(arrayOf(if(s.right) 1 else 0,s.height,if(s.cyan) 1 else 0,s.motion,if(s.thinFirst)1 else 0,if(s.appVolume && trusted)1 else 0,if(trusted)s.appPackages.joinToString(",") else "",s.theme,s.volumeTheme,s.mixerTheme,s.glassStrength,if(s.showMixerTabs)1 else 0,if(s.showSystemVolume)1 else 0,if(s.showSoundModes)1 else 0,if(s.mediaDuringCalls)1 else 0,if(s.horizontalBar)1 else 0,s.landscapeX,s.landscapeY,if(s.matchMixer)1 else 0,s.refractionPercent,s.blurRadiusDp,if(s.liquidBlur)1 else 0,s.glowStyle,s.glowIntensity,s.fillColor,s.iconColor,s.glassTint,s.customGlow,if(s.safeGlass)1 else 0,s.reflectionPercent,s.rimPercent,s.depthPercent,s.tintPercent,if(s.lockscreenBar)1 else 0,if(s.keepFull)1 else 0,if(s.showPercent)1 else 0,s.hudDuration,if(s.stepHaptics)1 else 0,if(s.batteryGlass)1 else 0,if(s.portraitLandscape)1 else 0,if(s.compactSize)1 else 0,if(s.bodyRefraction)1 else 0,if(s.fluidMotion)1 else 0,if(s.holdExpand)1 else 0,if(s.volumeTitle)1 else 0,if(s.pressDepth)1 else 0,if(s.darkRim)1 else 0,s.portraitBarStyle,s.portraitX,s.portraitY,if(s.customMotion)1 else 0,s.openSpeed,s.closeSpeed,s.expandSpeed,s.shrinkSpeed,s.fillSpeed,s.springDamping,s.stretchSpeed,s.stretchAmount,s.waveAmount,s.pressAmount,if(s.exactIosBar)1 else 0,s.exactMaterial,if(s.exactLandscapeMode)1 else 0,if(s.landscapeLiveBlur)1 else 0,if(s.landscapeLiquidFill)1 else 0,if(s.landscapeShowLabel)1 else 0,if(s.landscapeShowRouteButton)1 else 0,s.landscapeGlassIntensity,s.landscapeReflectionStrength,if(s.landscapeShowSpeaker)1 else 0,if(s.landscapeShowNumber)1 else 0,s.portraitExtras,s.landscapeExtras,s.landscapeRefraction,s.landscapeClarity,s.landscapeDispersion,s.landscapeDepth,if(s.portraitReference)1 else 0,s.portraitMaterial,s.portraitScale))
        }
    }
    override fun getType(uri: Uri): String? = if(uri==VolumeSettings.URI) "vnd.android.cursor.item/vnd.s23hype.iosvolume.position" else null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw SecurityException("Read only")
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw SecurityException("Read only")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw SecurityException("Read only")
}
