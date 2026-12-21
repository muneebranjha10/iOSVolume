package com.s23hype.iosvolume

import android.animation.ValueAnimator
import android.app.Activity
import android.os.Bundle
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.widget.*
import kotlin.math.*

class MainActivity : Activity() {
    private lateinit var preview: PositionPreview
    private lateinit var side: GlassChoice
    private lateinit var landscapeSide:GlassChoice
    private lateinit var landscapeX:SeekBar
    private lateinit var landscapeXLabel:TextView
    private lateinit var matchMixer:Switch
    private lateinit var themeChoice: GlassChoice
    private lateinit var sliderChoice:GlassChoice
    private lateinit var backgroundChoice:GlassChoice
    private lateinit var strengthChoice:GlassChoice
    private lateinit var refractionSlider:SeekBar
    private lateinit var blurRadiusSlider:SeekBar
    private lateinit var refractionLabel:TextView
    private lateinit var blurRadiusLabel:TextView
    private lateinit var liquidBlur:Switch
    private lateinit var glowChoice:GlassChoice
    private lateinit var glowSlider:SeekBar
    private lateinit var glowLabel:TextView
    private lateinit var fillButton:Button
    private lateinit var iconButton:Button
    private lateinit var tintButton:Button
    private lateinit var glowButton:Button
    private lateinit var safeGlass:Switch
    private lateinit var startup: GlassChoice
    private lateinit var barStyle: GlassChoice
    private lateinit var portraitAxis:GlassChoice
    private lateinit var portraitStyle:GlassChoice
    private lateinit var previewOrientation:GlassChoice
    private var previewLandscape=false
    private lateinit var portraitStyleGroup:View
    private lateinit var landscapeStyleGroup:View
    private lateinit var landscapeGlassGroup:View
    private lateinit var standardExactGroup:View
    private val standardBehaviorRows=ArrayList<View>()
    private val standardRefinementRows=ArrayList<View>()
    private fun editingExactLandscape()=previewLandscape && settings.exactLandscapeMode && (settings.landscapeExtras and HudExtras.ISLAND)==0
    private fun visibleGroups(page:Int):List<View>{
        val groups=pageGroups[page].orEmpty()
        if(page!=3)return groups
        return groups.filter{group->
            when(group){
                portraitStyleGroup->!previewLandscape && !previewSettings().exactLandscapeMode
                landscapeStyleGroup,landscapeGlassGroup->previewLandscape
                standardExactGroup->!editingExactLandscape() && (previewLandscape || settings.portraitBarStyle in 1..2)
                else->true
            }
        }
    }
    private fun refreshLayoutScope(){
        if(!::portraitStyleGroup.isInitialized || !::landscapeGlassGroup.isInitialized)return
        val standard=!editingExactLandscape()
        standardBehaviorRows.forEach{it.visibility=if(standard)View.VISIBLE else View.GONE}
        standardRefinementRows.forEach{it.visibility=if(standard)View.VISIBLE else View.GONE}
        barStyle.isEnabled=standard
        barStyle.alpha=if(standard)1f else .5f
        for(i in 0 until barStyle.childCount)barStyle.getChildAt(i).isEnabled=standard
        if(currentPage==3){
            val visible=visibleGroups(3)
            for(group in pageGroups[3].orEmpty()){
                val show=group in visible
                if(!show){group.animate().cancel();group.visibility=View.GONE}
                else if(group.visibility!=View.VISIBLE){
                    group.animate().cancel();group.alpha=1f;group.translationX=0f;group.translationY=0f
                    group.scaleX=1f;group.scaleY=1f;group.visibility=View.VISIBLE
                }
            }
            if(!previewLandscape)landscapeReferencePreview.stopDemo()
        }
    }
    private fun previewSettings()=settings.forDisplay(previewLandscape)
    private fun horizontalPosition(x:Float)=if(previewLandscape)settings.copy(landscapeX=x)else settings.copy(portraitX=x)
    private fun verticalPosition(y:Float)=if(!previewSettings().horizontalBar)settings.copy(height=y)else if(previewLandscape)settings.copy(landscapeY=y)else settings.copy(portraitY=y)
    private fun changeBarStyle(landscape:Boolean,style:Int){
        val old=settings.forDisplay(landscape)
        var next=if(landscape)settings.copy(horizontalBar=style!=0,portraitLandscape=style==2)else settings.copy(portraitBarStyle=style)
        // Preserve the chosen side and normalized height when switching axes.
        // Two horizontal styles share their stored position; do not reset it.
        if(!landscape && style==0)next=next.copy(portraitExtras=next.portraitExtras and HudExtras.ISLAND.inv())
        if(old.horizontalBar!=(style in 1..2)){
            if(style in 1..2){
                val x=if(old.right)1f else 0f
                next=if(landscape)next.copy(landscapeX=x,landscapeY=old.height)
                    else next.copy(portraitX=x,portraitY=old.height)
            }else{
                next=next.copy(right=old.landscapePositionX>=.5f,height=old.landscapeY)
            }
        }
        previewLandscape=landscape
        if(next!=settings)update(next)else render(false)
    }
    private lateinit var motion: GlassChoice
    private lateinit var height: SeekBar
    private lateinit var cyan: Switch
    private lateinit var appsEnabled: Switch
    private lateinit var chooseApps: Button
    private lateinit var showTabs:Switch
    private lateinit var showSystem:Switch
    private lateinit var showModes:Switch
    private lateinit var mediaDuringCalls:Switch
    private lateinit var lockscreenBar:Switch
    private lateinit var keepFull:Switch
    private lateinit var showPercent:Switch
    private lateinit var stepHaptics:Switch
    private lateinit var batteryGlass:Switch
    private lateinit var hudDuration:GlassChoice
    private lateinit var customMotionSwitch:Switch
    private lateinit var motionSandbox:CapsuleView
    private lateinit var motionSandboxFrame:FrameLayout
    private val motionLabels=ArrayList<TextView>()
    private val motionSliders=ArrayList<SeekBar>()
    private var sandboxLevel=.55f
    private var sandboxBackdrop:Bitmap?=null
    private var sandboxBlurred:Bitmap?=null
    private var sandboxBlurRadius=-1
    private var sandboxConfig:VolumeSettings?=null
    private lateinit var compactSizeSwitch:Switch
    private lateinit var exactIosSwitch:Switch
    private lateinit var exactLandscapeSwitch:Switch
    private lateinit var landscapeReferencePreview:PositionPreview
    private val extraSwitches=ArrayList<Switch>()
    private lateinit var featureOrientation:TextView
    private val lensSliders=ArrayList<SeekBar>()
    private val lensLabels=ArrayList<TextView>()
    private val landscapeOptionSwitches=ArrayList<Switch>()
    private val landscapeOptionSliders=ArrayList<SeekBar>()
    private val landscapeOptionLabels=ArrayList<TextView>()
    private lateinit var portraitScaleLabel:TextView
    private lateinit var portraitScaleBar:SeekBar
    private lateinit var portraitSizePresets:LinearLayout
    private lateinit var exactMaterialChoice:GlassChoice
    private lateinit var bodyRefractionSwitch:Switch
    private lateinit var fluidMotionSwitch:Switch
    private lateinit var holdExpandSwitch:Switch
    private lateinit var volumeTitleSwitch:Switch
    private lateinit var pressDepthSwitch:Switch
    private lateinit var darkRimSwitch:Switch
    private lateinit var body: LinearLayout
    private lateinit var screenScroll:ScrollView
    private lateinit var menu:LinearLayout
    private lateinit var hero:View
    private lateinit var pageTitle:TextView
    private lateinit var backButton:View
    private lateinit var opticsPreview:PositionPreview
    private val extraLabels=ArrayList<TextView>()
    private val extraSliders=ArrayList<SeekBar>()
    private var pageSerial=0
    private var navigationSerial=0
    private var pendingPage:Int?=null
    private var exiting=false
    private lateinit var footer:View
    private val pageGroups=linkedMapOf<Int,MutableList<View>>()
    private var currentPage=0
    private val pageNames=mapOf(0 to "Overview",3 to "Volume bar",4 to "Mixer",5 to "About")
    private lateinit var atmosphere: SettingsAtmosphere
    private val panels=mutableListOf<LinearLayout>()
    private val glassViews=mutableListOf<View>()
    private var blurListener:java.util.function.Consumer<Boolean>?=null
    private var blurSupported=false
    private var settings=VolumeSettings()
    private val saveHandler=android.os.Handler(android.os.Looper.getMainLooper())
    private var savePending=false
    private val saveLatest=Runnable{savePending=false;VolumeSettings.save(this,settings)}
    private fun flushSettings(){if(savePending){saveHandler.removeCallbacks(saveLatest);saveLatest.run()}}
    private var updating=false
    private var themeBlend=0f
    private var themeAnimator:ValueAnimator?=null
    private var entrancePlayed=false
    private var welcome:WelcomeFlow?=null
    private fun tr(s:String)=UiText.tr(this,s)
    private fun dp(v:Int)=(v*resources.displayMetrics.density+.5f).toInt()
    internal fun applySetup(size:Int,showLocked:Boolean){
        update(settings.copy(portraitScale=PanelSize.bound(size),lockscreenBar=showLocked))
        flushSettings()
    }
    private fun update(next:VolumeSettings,animate:Boolean=true){
        if(next==settings)return
        val changedTheme=next.theme!=settings.theme
        settings=next
        if(animate){saveHandler.removeCallbacks(saveLatest);saveLatest.run()}
        else if(!savePending){savePending=true;saveHandler.postDelayed(saveLatest,70L)}
        render(animate)
        if(changedTheme)animateTheme(settings.theme.toFloat())
    }
    private fun materialFor(view:View,radius:Float):android.graphics.drawable.Drawable =
        AmoledGlass.card(view.context,radius)
    private fun applyTheme(){
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.BLACK))
        atmosphere.pauseMotion()
        glassViews.forEach{it.invalidate()}
        listOf(themeChoice,sliderChoice,backgroundChoice,strengthChoice,side,landscapeSide,startup,barStyle,portraitStyle,portraitAxis,previewOrientation,motion,glowChoice,hudDuration,exactMaterialChoice).forEach{it.material=2f}
    }
    private fun animateTheme(target:Float){applyTheme()}
    private fun render(animate:Boolean=true){
        updating=true
        side.select(if(settings.right)1 else 0,animate)
        val previewConfig=previewSettings()
        val referenceOn=previewConfig.shapedBar
        val showSize=!previewLandscape && previewConfig.beta4Glass
        portraitScaleLabel.visibility=if(showSize)View.VISIBLE else View.GONE
        portraitScaleBar.visibility=portraitScaleLabel.visibility
        portraitScaleLabel.text="Panel size · ${settings.portraitScale}%"
        portraitScaleBar.progress=settings.portraitScale-PanelSize.MIN
        portraitSizePresets.visibility=portraitScaleLabel.visibility
        for(i in 0 until portraitSizePresets.childCount){
            val chip=portraitSizePresets.getChildAt(i) as Button
            val active=chip.tag==settings.portraitScale
            chip.isSelected=active
            chip.setTextColor(if(active)0xff89dcff.toInt() else Color.WHITE)
        }
        val special=previewConfig.horizontalBar
        previewOrientation.select(if(previewLandscape)1 else 0,animate)
        // The active row always provides physical left/right positioning.
        side.visibility=if(special)View.GONE else View.VISIBLE
        landscapeSide.visibility=if(special)View.VISIBLE else View.GONE
        landscapeX.visibility=if(special)View.VISIBLE else View.GONE
        landscapeXLabel.visibility=if(special)View.VISIBLE else View.GONE
        val x=previewConfig.landscapePositionX
        landscapeSide.select(if(x<.25f)0 else if(x>.75f)2 else 1,animate)
        if(landscapeX.progress!=(x*100).toInt())landscapeX.progress=(x*100).toInt()
        landscapeXLabel.text="${tr("Horizontal position")} · ${(x*100).toInt()}%"
        themeChoice.select(settings.theme,animate)
        sliderChoice.select(settings.sliderTheme,animate)
        backgroundChoice.select(settings.resolvedMixerTheme,animate)
        matchMixer.isChecked=settings.matchMixer
        backgroundChoice.alpha=if(settings.matchMixer).65f else 1f
        strengthChoice.select(settings.glassStrength,animate)
        refractionSlider.progress=settings.refractionPercent
        val values=listOf(settings.reflectionPercent,settings.rimPercent,settings.depthPercent,settings.tintPercent)
        val names=listOf("Reflection", "Rim brightness", "Shadow depth", "Tint strength").map{tr(it)}
        for(i in extraSliders.indices){extraSliders[i].progress=values[i];extraLabels[i].text="${names[i]}  ·  ${values[i]}%"}
        blurRadiusSlider.progress=settings.blurRadiusDp
        refractionLabel.text="${tr("Refraction")} · ${settings.refractionPercent}%"
        blurRadiusLabel.text="${tr("Blur radius")} · ${settings.blurRadiusDp} dp"
        liquidBlur.isChecked=settings.liquidBlur
        glowChoice.select(settings.glowStyle,animate)
        glowSlider.progress=settings.glowIntensity
        glowSlider.isEnabled=settings.glowStyle!=0
        glowSlider.alpha=if(settings.glowStyle!=0)1f else .45f
        glowLabel.text="${tr("Glow intensity")} · ${settings.glowIntensity}%"
        startup.select(if(settings.thinFirst && !settings.keepFull)0 else 1,animate)
        startup.isEnabled=!settings.keepFull
        startup.alpha=if(settings.keepFull).45f else 1f
        for(i in 0 until startup.childCount)startup.getChildAt(i).isEnabled=!settings.keepFull
        keepFull.isChecked=settings.keepFull
        showPercent.isChecked=settings.showPercent
        stepHaptics.isChecked=settings.stepHaptics
        batteryGlass.isChecked=settings.batteryGlass
        hudDuration.select(settings.hudDuration,animate)
        customMotionSwitch.isChecked=settings.customMotion
        customMotionSwitch.isEnabled=!referenceOn
        val motionValues=listOf(settings.openSpeed,settings.closeSpeed,settings.expandSpeed,settings.shrinkSpeed,settings.fillSpeed,settings.springDamping,settings.stretchSpeed,settings.stretchAmount,settings.waveAmount,settings.pressAmount)
        val motionMin=listOf(50,50,50,50,50,75,50,0,0,0)
        val motionNames=listOf("Opening speed","Closing speed","Expansion speed","Shrinking speed","Volume fill speed","Spring damping","Stretch return speed","Stretch strength","Liquid wave intensity","Button press strength")
        for(i in motionSliders.indices){motionSliders[i].progress=motionValues[i]-motionMin[i];motionSliders[i].isEnabled=settings.customMotion && !referenceOn;motionLabels[i].alpha=if(settings.customMotion && !referenceOn)1f else .5f;motionLabels[i].text="${tr(motionNames[i])} · ${motionValues[i]}%"}
        refreshMotionSandbox()
        exactIosSwitch.isChecked=referenceOn
        exactLandscapeSwitch.isChecked=settings.exactLandscapeMode
        landscapeReferencePreview.applySettings(settings.copy(exactLandscapeMode=true,landscapeExtras=settings.landscapeExtras and HudExtras.ISLAND.inv()).forDisplay(true),animate,true)
        if(::featureOrientation.isInitialized)featureOrientation.text=tr(if(previewLandscape)"Landscape" else "Portrait")
        val extraMask=settings.orientationExtras(previewLandscape)
        extraSwitches.forEachIndexed{i,v->v.isChecked=(extraMask and (1 shl i))!=0}
        val lensValues=listOf(settings.landscapeRefraction,settings.landscapeClarity,settings.landscapeDispersion,settings.landscapeDepth)
        val lensNames=listOf("Refraction strength","Glass clarity","Chromatic dispersion","Optical depth")
        lensSliders.forEachIndexed{i,v->v.progress=lensValues[i];lensLabels[i].text="${lensNames[i]} · ${lensValues[i]}%"}
        val landscapeFlags=listOf(settings.landscapeLiveBlur,settings.landscapeLiquidFill,settings.landscapeShowRouteButton,settings.landscapeShowLabel,settings.landscapeShowNumber)
        landscapeOptionSwitches.forEachIndexed{i,v->v.isChecked=landscapeFlags[i];v.isEnabled=true}
        val landscapeValues=listOf(settings.landscapeGlassIntensity,settings.landscapeReflectionStrength)
        landscapeOptionSliders.forEachIndexed{i,v->v.progress=landscapeValues[i];v.isEnabled=true;landscapeOptionLabels[i].text="${tr(if(i==0)"Landscape glass intensity" else "Landscape reflection strength")} · ${landscapeValues[i]}%" }
        landscapeSide.isEnabled=true;landscapeX.isEnabled=true;height.isEnabled=true
        for(i in 0 until landscapeSide.childCount)landscapeSide.getChildAt(i).isEnabled=true
        exactMaterialChoice.select(if(previewLandscape)settings.exactMaterial else settings.portraitMaterial,animate)
        exactMaterialChoice.isEnabled=referenceOn
        exactMaterialChoice.alpha=if(referenceOn)1f else .5f
        for(i in 0 until exactMaterialChoice.childCount)exactMaterialChoice.getChildAt(i).isEnabled=referenceOn
        compactSizeSwitch.isChecked=settings.compactSize
        bodyRefractionSwitch.isChecked=settings.bodyRefraction
        fluidMotionSwitch.isChecked=settings.fluidMotion
        holdExpandSwitch.isChecked=settings.holdExpand
        volumeTitleSwitch.isChecked=settings.volumeTitle
        pressDepthSwitch.isChecked=settings.pressDepth
        darkRimSwitch.isChecked=settings.darkRim
        barStyle.select(if(!settings.horizontalBar)0 else if(settings.portraitLandscape)2 else 1,animate)
        portraitStyle.select(settings.portraitBarStyle.coerceAtMost(3),animate)
        portraitAxis.visibility=if(previewLandscape)View.GONE else View.VISIBLE
        portraitAxis.select(if(previewConfig.horizontalBar)1 else 0,animate)
        motion.select(settings.motion,animate)
        val y=if(special)previewConfig.landscapeY else settings.height
        if(height.progress!=(y*100).toInt())height.progress=(y*100).toInt()
        cyan.isChecked=settings.cyan
        safeGlass.isChecked=settings.safeGlass
        fillButton.text="${tr("Bar fill")} · ${colorLabel(settings.fillColor)}"
        iconButton.text="${tr("Icons")} · ${if(settings.cyan)tr("Cyan") else colorLabel(settings.iconColor)}"
        tintButton.text="${tr("Glass tint")} · ${colorLabel(settings.glassTint)}"
        glowButton.text="${tr("Glow color")} · ${colorLabel(settings.customGlow)}"
        appsEnabled.isChecked=settings.appVolume
        showTabs.isChecked=settings.showMixerTabs
        showSystem.isChecked=settings.showSystemVolume
        showModes.isChecked=settings.showSoundModes
        mediaDuringCalls.isChecked=settings.mediaDuringCalls
        lockscreenBar.isChecked=settings.lockscreenBar
        chooseApps.visibility=if(settings.appVolume)View.VISIBLE else View.GONE
        chooseApps.alpha=if(settings.appVolume)1f else .45f
        chooseApps.text="${tr("Choose apps")} · ${settings.appPackages.size}"
        preview.applySettings(previewConfig.copy(thinFirst=previewConfig.thinFirst && !previewConfig.keepFull),animate,previewLandscape)
        // The Appearance page edits the standard material, not the independent landscape lens.
        opticsPreview.applySettings(settings.copy(exactLandscapeMode=false).forDisplay(previewLandscape).copy(thinFirst=false),animate,previewLandscape)
        refreshLayoutScope()
        updating=false
    }
    private fun refreshMotionSandbox(){
        if(!::motionSandbox.isInitialized)return
        val cfg=previewSettings()
        if(cfg==sandboxConfig)return
        val geometryChanged=sandboxConfig?.exactLandscapeMode!=cfg.exactLandscapeMode || sandboxConfig?.horizontalBar!=cfg.horizontalBar || sandboxConfig?.portraitLandscape!=cfg.portraitLandscape || sandboxConfig?.shapedBar!=cfg.shapedBar
        sandboxConfig=cfg
        val sw=if(cfg.shapedBar)(if(cfg.horizontalBar)ExactIosGeometry.SLOT_LONG else ExactIosGeometry.SLOT_SHORT).toInt() else if(cfg.horizontalBar)if(cfg.portraitLandscape)230 else 204 else 100
        val sh=if(cfg.shapedBar)(if(cfg.horizontalBar)ExactIosGeometry.SLOT_SHORT else ExactIosGeometry.SLOT_LONG).toInt() else if(cfg.horizontalBar)if(cfg.portraitLandscape)100 else 80 else 230
        if(geometryChanged)motionSandbox.layoutParams=FrameLayout.LayoutParams(if(cfg.exactLandscapeMode)-1 else dp(sw),if(cfg.exactLandscapeMode)dp(110) else dp(sh),Gravity.CENTER)
        motionSandbox.setStyle(cfg)
        if(currentPage==6){if(geometryChanged)motionSandbox.open(cfg.thinFirst && !cfg.keepFull);bindSandboxBackdrop()}
    }
    private fun bindSandboxBackdrop(){
        if(currentPage!=6 || !::motionSandbox.isInitialized || !motionSandbox.isAttachedToWindow)return
        val frame=motionSandboxFrame
        if(frame.width<=0 || frame.height<=0 || motionSandbox.width<=0 || motionSandbox.height<=0)return
        val raw=sandboxBackdrop ?: Bitmap.createBitmap(192,144,Bitmap.Config.ARGB_8888).also{bmp->
            val c=Canvas(bmp);val p=Paint(Paint.ANTI_ALIAS_FLAG)
            p.shader=LinearGradient(0f,0f,192f,144f,intArrayOf(0xff223750.toInt(),0xff718eaa.toInt(),0xff473659.toInt()),null,Shader.TileMode.CLAMP)
            c.drawRect(0f,0f,192f,144f,p);p.shader=null
            p.color=0xffb88fae.toInt();c.drawCircle(137f,91f,52f,p)
            p.color=0xff729cb5.toInt();c.drawCircle(33f,30f,49f,p)
            p.color=0x64ffffff;p.strokeWidth=1.5f
            for(i in -4..9)c.drawLine(i*29f,0f,i*29f+112f,144f,p)
            sandboxBackdrop=bmp
            frame.background=android.graphics.drawable.BitmapDrawable(resources,bmp).apply{gravity=Gravity.FILL;setFilterBitmap(true)}
        }
        val cfg=previewSettings()
        val radius=if(cfg.sliderTheme!=2 || cfg.liquidBlur || cfg.safeGlass)cfg.blurRadiusDp else 0
        if(sandboxBlurRadius!=radius || sandboxBlurred==null){
            sandboxBlurRadius=radius
            sandboxBlurred=if(radius==0)raw else runCatching{MixerBackdropBlur().apply(raw,radius*resources.displayMetrics.density*raw.width/frame.width.toFloat())}.getOrDefault(raw)
        }
        val crop=Rect(-motionSandbox.left,-motionSandbox.top,frame.width-motionSandbox.left,frame.height-motionSandbox.top)
        val soft=sandboxBlurred ?: raw
        motionSandbox.setPreviewBackdrop(soft,crop,raw)
    }
    private fun resumeSandbox(){
        if(currentPage!=6 || !::motionSandbox.isInitialized)return
        motionSandbox.open(previewSettings().thinFirst && !previewSettings().keepFull)
        motionSandbox.syncActualVolume(sandboxLevel)
        motionSandboxFrame.post{if(currentPage==6 && !isDestroyed)bindSandboxBackdrop()}
    }
    private fun colorLabel(color:Int):String=if(color==0)tr("Auto") else String.format(java.util.Locale.US,"#%06X",color and 0xffffff)
    private fun chooseColor(title:String,current:Int,defaultColor:Int,change:(Int)->Unit){
        val dialog=android.app.Dialog(this,R.style.GlassMotionDialog)
        val layout=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(18),dp(20),dp(18));background=AmoledGlass.card(context,30f,true)}
        layout.addView(text(title,23f,Color.WHITE,true))
        layout.addView(text("Choose any color",12f,0xffa7b5ca.toInt()).apply{setPadding(0,dp(4),0,dp(14))})
        var chosen=if(current==0)0xfffafaf8.toInt()else current
        var editing=false
        val hsv=FloatArray(3);Color.colorToHSV(chosen,hsv)
        val sample=text(colorLabel(chosen),18f,Color.BLACK,true).apply{gravity=Gravity.CENTER;background=shape(chosen,18)}
        layout.addView(sample,LinearLayout.LayoutParams(-1,dp(76)))
        val field=EditText(this).apply{isSingleLine=true;hint="#RRGGBB";setTextColor(Color.WHITE);setHintTextColor(0xff9caabf.toInt());setText(colorLabel(chosen));inputType=android.text.InputType.TYPE_CLASS_TEXT;setPadding(dp(13),0,dp(13),0);background=AmoledGlass.card(context,15f)}
        layout.addView(field,LinearLayout.LayoutParams(-1,dp(49)).apply{topMargin=dp(12)})
        val names=listOf("Hue","Saturation","Brightness").map{tr(it)}
        val bars=ArrayList<SeekBar>()
        val labels=ArrayList<TextView>()
        fun redraw(fromField:Boolean=false){
            sample.background=shape(chosen,18);sample.text=colorLabel(chosen);sample.setTextColor(if(Color.luminance(chosen)>.45f)Color.BLACK else Color.WHITE)
            editing=true
            if(!fromField){field.setText(colorLabel(chosen));field.setSelection(field.text.length)}
            for(i in bars.indices){bars[i].progress=if(i==0)hsv[i].roundToInt().coerceIn(0,359)else (hsv[i]*100).roundToInt();labels[i].text=names[i]+"  "+bars[i].progress+(if(i==0)"°" else "%")}
            editing=false
        }
        for(i in 0..2){
            val label=text(names[i],12f,0xffbdcadb.toInt(),true);labels.add(label)
            layout.addView(label,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(10)})
            val bar=GlassSeekBar(this).apply{max=if(i==0)359 else 100;contentDescription=names[i];hueTrack=i==0}
            bars.add(bar);layout.addView(bar,LinearLayout.LayoutParams(-1,dp(34)))
            bar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(view:SeekBar?,progress:Int,fromUser:Boolean){if(fromUser && !editing){hsv[i]=if(i==0)progress.toFloat()else progress/100f;chosen=Color.HSVToColor(hsv);redraw()}}
                override fun onStartTrackingTouch(view:SeekBar?){}
                override fun onStopTrackingTouch(view:SeekBar?){}
            })
        }
        val swatches=intArrayOf(0xfffafaf8.toInt(),0xff00b9d7.toInt(),0xff347bff.toInt(),0xffa66aff.toInt(),0xffed75bd.toInt(),0xff32c875.toInt(),0xffff9a35.toInt(),0xfff54852.toInt(),0xff111111.toInt())
        for(row in swatches.toList().chunked(5)){
            val line=LinearLayout(this).apply{gravity=Gravity.CENTER;orientation=LinearLayout.HORIZONTAL}
            for(color in row){val swatch=View(this).apply{background=shape(color,50,0x55ffffff);contentDescription=colorLabel(color);isClickable=true;isFocusable=true;AppMotion.press(this,.88f);setOnClickListener{chosen=color;Color.colorToHSV(chosen,hsv);redraw();performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)}}
                line.addView(swatch,LinearLayout.LayoutParams(0,dp(29),1f).apply{setMargins(dp(2),dp(2),dp(2),dp(2))})}
            layout.addView(line,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(10)})
        }
        field.addTextChangedListener(object:android.text.TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){if(editing)return;val raw=s.toString().trim().removePrefix("#");if(raw.length==6){val next=runCatching{Color.parseColor("#"+raw)}.getOrNull();if(next!=null){chosen=next;Color.colorToHSV(chosen,hsv);redraw(true)}}}
            override fun afterTextChanged(s:android.text.Editable?){}
        })
        layout.addView(action("System accent"){chosen=getColor(android.R.color.system_accent1_500);Color.colorToHSV(chosen,hsv);redraw()},LinearLayout.LayoutParams(-1,dp(44)).apply{topMargin=dp(9)})
        val actions=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        actions.addView(action("Reset"){change(defaultColor);dialog.dismiss()},LinearLayout.LayoutParams(0,dp(45),1f).apply{rightMargin=dp(6)})
        actions.addView(action("Cancel"){dialog.dismiss()},LinearLayout.LayoutParams(0,dp(45),1f).apply{rightMargin=dp(6)})
        actions.addView(action("Apply"){
            val raw=field.text.toString().trim().removePrefix("#")
            val valid=if(raw.length==6)runCatching{Color.parseColor("#"+raw)}.getOrNull()else null
            if(valid==null)field.error=tr("Enter six hex digits") else {change(valid);dialog.dismiss()}
        }.apply{background=AmoledGlass.ripple(context,16f,true);setTextColor(Color.WHITE)},LinearLayout.LayoutParams(0,dp(45),1f))
        layout.addView(actions,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})
        val scroll=ScrollView(this).apply{isVerticalScrollBarEnabled=false;addView(layout)}
        dialog.setContentView(scroll);redraw();dialog.show()
        dialog.window?.apply{setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));setLayout((resources.displayMetrics.widthPixels-dp(32)).coerceAtMost(dp(430)),WindowManager.LayoutParams.WRAP_CONTENT);setDimAmount(.65f);setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)}
    }
    private fun pickApps(){
        val intent=android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        val apps=packageManager.queryIntentActivities(intent,0).distinctBy{it.activityInfo.packageName}
            .filter{it.activityInfo.packageName!=packageName}.sortedBy{it.loadLabel(packageManager).toString().lowercase()}
        val selected=settings.appPackages.toMutableSet()
        android.app.AlertDialog.Builder(this,R.style.GlassMotionAlertDialog).setTitle(tr("Individual app volume"))
            .setMultiChoiceItems(apps.map{it.loadLabel(packageManager).toString()}.toTypedArray(),BooleanArray(apps.size){apps[it].activityInfo.packageName in selected}){_,i,checked->
                val pkg=apps[i].activityInfo.packageName
                if(checked)selected.add(pkg)else selected.remove(pkg)
            }.setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Save")){_,_->update(settings.copy(appPackages=selected.toSet()))}.show()
    }
    private fun text(label:String,size:Float,color:Int=Color.WHITE,medium:Boolean=false)=TextView(this).apply{
        text=tr(label);textSize=size;setTextColor(color);includeFontPadding=false;gravity=Gravity.START or Gravity.CENTER_VERTICAL
        setLineSpacing(dp(2).toFloat(),1f)
        typeface=Typeface.create(if(medium)"sans-serif-medium" else "sans-serif",Typeface.NORMAL)
    }
    private fun section(title:String):LinearLayout{
        val group=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL;setPadding(dp(19),dp(19),dp(19),dp(19))
        }
        panels.add(group);glassViews.add(group)
        group.background=materialFor(group,26f)
        group.elevation=0f
        body.addView(group,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(15)})
        group.addView(text(title,20f,Color.WHITE,true).apply{letterSpacing=-.025f},LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
        val help=if(title=="Individual app volume")FeatureHelp.help(this,title) else ""
        if(help.isNotEmpty())group.addView(text(help,13f,0xffb6c1d2.toInt()),LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(12)})
        return group
    }
    private fun shape(color:Int,radius:Int=20,stroke:Int=0):GradientDrawable=GradientDrawable().apply{
        setColor(color);cornerRadius=dp(radius).toFloat();if(stroke!=0)setStroke(dp(1),stroke)
    }
    private fun menuRow(title:String,subtitle:String,page:Int):View{
        val line=LinearLayout(this).apply{
            orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(15),dp(13),dp(15),dp(13))
            background=AmoledGlass.ripple(context,24f)
            isClickable=true;isFocusable=true;contentDescription="${tr(title)}, ${tr(subtitle)}"
            setOnClickListener{performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);showPage(page,true)}
            AppMotion.press(this,.965f)
        }
        line.addView(GlassMenuIcon(this,page).apply{background=AmoledGlass.card(context,16f,true)},LinearLayout.LayoutParams(dp(48),dp(48)))
        val labels=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.START or Gravity.CENTER_VERTICAL;setPaddingRelative(dp(13),0,dp(8),0)}
        labels.addView(text(title,17f,Color.WHITE,true).apply{letterSpacing=-.015f});labels.addView(text(subtitle,12f,0xffa6a8b1.toInt()).apply{setPadding(0,dp(4),0,0)})
        line.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
        line.addView(MenuChevron(this,false),LinearLayout.LayoutParams(dp(24),dp(44)))
        return line
    }
    private fun showPage(page:Int,animate:Boolean){
        if(exiting || isDestroyed)return
        val target=page.takeIf{it in pageNames} ?: 0
        if(pendingPage==target)return
        val token=++navigationSerial
        pendingPage=null
        screenScroll.animate().cancel()
        if(!animate || !AppMotion.enabled() || target==currentPage){
            screenScroll.alpha=1f;screenScroll.translationX=0f;screenScroll.scaleX=1f;screenScroll.scaleY=1f
            commitPage(target,animate && AppMotion.enabled());return
        }
        pendingPage=target
        val direction=(if(target==0)1f else -1f)*(if(body.layoutDirection==View.LAYOUT_DIRECTION_RTL)-1f else 1f)
        // The outgoing page is still visible until its short exit completes.
        screenScroll.animate().alpha(0f).translationX(dp(20)*direction).scaleX(.985f).scaleY(.985f)
            .setStartDelay(0L).setDuration(120L).setInterpolator(AppMotion.exitCurve)
            .withEndAction{
                if(token==navigationSerial && !isDestroyed && !exiting){
                    pendingPage=null
                    screenScroll.alpha=1f;screenScroll.translationX=0f;screenScroll.scaleX=1f;screenScroll.scaleY=1f
                    commitPage(target,true)
                }
            }.start()
    }
    private fun commitPage(page:Int,animate:Boolean){
        val previous=currentPage
        currentPage=page.takeIf{it in pageNames} ?: 0
        val token=++pageSerial
        pageTitle.text=if(currentPage==0)"iOSVolume" else tr(pageNames.getValue(currentPage))
        backButton.visibility=if(currentPage==0)View.INVISIBLE else View.VISIBLE
        hero.visibility=if(currentPage==0)View.VISIBLE else View.GONE
        menu.visibility=if(currentPage==0)View.VISIBLE else View.GONE
        footer.visibility=if(currentPage==0 || currentPage==5)View.VISIBLE else View.GONE
        val visible=visibleGroups(currentPage)
        for(group in panels){group.animate().cancel();group.alpha=1f;group.translationY=0f;group.scaleX=1f;group.scaleY=1f;group.visibility=if(group in visible)View.VISIBLE else View.GONE}
        if(currentPage!=3){preview.stopDemo();landscapeReferencePreview.stopDemo()}
        if(currentPage!=6)motionSandbox.dispose() else resumeSandbox()
        if(currentPage!=1)opticsPreview.stopDemo()
        val entering=if(currentPage==0)listOf(hero)+ (0 until menu.childCount).map{menu.getChildAt(it)} else visible
        val direction=(if(currentPage==0 && previous!=0)-1f else 1f)*(if(body.layoutDirection==View.LAYOUT_DIRECTION_RTL)-1f else 1f)
        for(v in entering){v.animate().cancel();v.alpha=1f;v.translationX=0f;v.translationY=0f;v.scaleX=1f;v.scaleY=1f}
        if(animate && AppMotion.enabled()){
            entering.forEach{v->v.alpha=0f;v.translationX=dp(24)*direction;v.translationY=dp(5).toFloat()}
        }
        body.requestLayout()
        screenScroll.post{
            if(token!=pageSerial || isDestroyed)return@post
            screenScroll.scrollTo(0,0)
            if(animate && ValueAnimator.areAnimatorsEnabled()){
                entering.forEachIndexed{i,v->
                    v.alpha=0f;v.translationX=dp(24)*direction;v.translationY=dp(5).toFloat()
                    v.animate().alpha(1f).translationX(0f).translationY(0f).setStartDelay((i*18L).coerceAtMost(72L)).setDuration(300L).setInterpolator(AppMotion.enterCurve).start()
                }
                pageTitle.animate().cancel();pageTitle.alpha=.35f;pageTitle.translationX=dp(8)*direction
                pageTitle.animate().alpha(1f).translationX(0f).setDuration(330L).start()
                if(currentPage==1)opticsPreview.playDemo() else if(currentPage==3)preview.playDemo()
            }
        }
    }
    private fun action(label:String,onClick:()->Unit)=Button(this).apply{
        text=tr(label);isAllCaps=false;textSize=14f;setTextColor(Color.WHITE);includeFontPadding=false;gravity=Gravity.CENTER;maxLines=2
        setAutoSizeTextTypeUniformWithConfiguration(11,14,1,android.util.TypedValue.COMPLEX_UNIT_SP)
        minHeight=0;minimumHeight=0;setPadding(dp(14),0,dp(14),0)
        background=AmoledGlass.ripple(context,18f,true)
        AppMotion.press(this,.95f)
        setOnClickListener{performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);onClick()}
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        if(AppMotion.enabled()){
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN,R.anim.glass_activity_enter,R.anim.glass_activity_under)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE,R.anim.glass_activity_reveal,R.anim.glass_activity_exit)
        }
        settings=VolumeSettings.local(this);themeBlend=settings.theme.toFloat()
        window.statusBarColor=Color.TRANSPARENT;window.navigationBarColor=Color.TRANSPARENT
        window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.decorView.systemUiVisibility=0
        window.insetsController?.setSystemBarsAppearance(0,android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS)
        window.isNavigationBarContrastEnforced=false
        blurSupported=false
        val root=FrameLayout(this)
        root.post{RefreshTarget.apply(window,root)}
        atmosphere=SettingsAtmosphere(this)
        atmosphere.setMaterial(2f,false)
        root.addView(atmosphere,FrameLayout.LayoutParams(-1,-1))
        val shell=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        root.addView(shell,FrameLayout.LayoutParams(-1,-1))
        val scroll=ScrollView(this).apply{isFillViewport=true;isVerticalScrollBarEnabled=false;clipToPadding=false};screenScroll=scroll
        body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(8),dp(18),dp(24))}
        scroll.addView(body,FrameLayout.LayoutParams(-1,-2));shell.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        root.setOnApplyWindowInsetsListener{_,insets->
            val bars=insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            shell.setPadding(bars.left,bars.top,bars.right,bars.bottom)
            insets
        }
        val toolbar=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(18),dp(8),dp(18),dp(10));background=AmoledGlass.card(context,0f,true)}
        backButton=MenuChevron(this,true).apply{contentDescription=tr("Back to menu");isClickable=true;isFocusable=true;background=AmoledGlass.ripple(context,22f,true);setOnClickListener{showPage(0,true)}}
        AppMotion.press(backButton,.90f)
        toolbar.addView(backButton,LinearLayout.LayoutParams(dp(44),dp(44)))
        pageTitle=text("iOSVolume",23f,Color.WHITE,true).apply{gravity=Gravity.CENTER;letterSpacing=-.025f;isSingleLine=true;ellipsize=android.text.TextUtils.TruncateAt.END;setPadding(dp(8),0,dp(8),0);setAutoSizeTextTypeUniformWithConfiguration(14,23,1,android.util.TypedValue.COMPLEX_UNIT_SP)}
        toolbar.addView(pageTitle,LinearLayout.LayoutParams(0,dp(50),1f))
        toolbar.addView(text("文",18f,0xffd6e5ff.toInt(),true).apply{
            gravity=Gravity.CENTER;contentDescription=tr("Language");isClickable=true;isFocusable=true
            background=AmoledGlass.ripple(context,22f,true)
            AppMotion.press(this,.90f)
            setOnClickListener{UiText.choose(this@MainActivity)}
        },LinearLayout.LayoutParams(dp(44),dp(44)))
        shell.addView(toolbar,0,LinearLayout.LayoutParams(-1,-2))
        val header=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(dp(20),dp(8),dp(20),dp(22));background=AmoledGlass.card(context,32f,true)}
        header.addView(GlassHero(this),LinearLayout.LayoutParams(-1,dp(122)))
        header.addView(text("1.5.0-beta  ·  s23_hype",12f,0xffb5c8e8.toInt()).apply{gravity=Gravity.CENTER;setPadding(dp(14),dp(6),dp(14),dp(6));background=AmoledGlass.card(context,20f)},LinearLayout.LayoutParams(-2,-2).apply{topMargin=dp(14)})
        body.addView(header,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(10)})
        hero=header
        menu=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        body.addView(menu,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(17)})
        val entries=listOf(
            Triple(3,"Volume bar","Size, position and timing"),
            Triple(4,"Mixer","Sound modes and app volume"),
            Triple(5,"About","Language, privacy and licenses")
        )
        entries.forEach{(page,title,subtitle)->
            menu.addView(menuRow(title,subtitle,page),LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(11)})
        }

        val appearance=section("Default material")
        themeChoice=GlassChoice(this,listOf("Frosted Glass","Live Blur","Liquid Glass")){update(settings.copy(theme=it))}
        appearance.addView(themeChoice,LinearLayout.LayoutParams(-1,dp(48)))
        val volumeAppearance=section("Volume appearance")
        volumeAppearance.addView(text("Standard bars and mixer. Exact Landscape Glass has its own material controls.",12f,0xffaab7ca.toInt()))
        volumeAppearance.addView(action("Exact Landscape Glass settings"){previewLandscape=true;render(false);showPage(3,true)},LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8);bottomMargin=dp(10)})
        volumeAppearance.addView(text("Standalone volume bar",13f,0xffc7d1df.toInt()))
        sliderChoice=GlassChoice(this,listOf("Frosted","Live Blur","Liquid Glass")){update(settings.copy(volumeTheme=it))}
        volumeAppearance.addView(sliderChoice,LinearLayout.LayoutParams(-1,dp(48)).apply{topMargin=dp(8)})
        volumeAppearance.addView(text("System & Apps mixer (all sliders)",13f,0xffc7d1df.toInt()),LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(14)})
        matchMixer=Switch(this).apply{text=tr("Match volume bar material");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(matchMixer=checked))}}
        volumeAppearance.addView(matchMixer,LinearLayout.LayoutParams(-1,dp(48)))
        backgroundChoice=GlassChoice(this,listOf("Frosted","Live Blur","Liquid Glass")){update(settings.copy(mixerTheme=it,matchMixer=false))}
        volumeAppearance.addView(backgroundChoice,LinearLayout.LayoutParams(-1,dp(48)).apply{topMargin=dp(8)})
        volumeAppearance.addView(text("Liquid Glass intensity",13f,0xffc7d1df.toInt()),LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(14)})
        strengthChoice=GlassChoice(this,listOf("Soft","Heavy")){update(settings.copy(glassStrength=it))}
        volumeAppearance.addView(strengthChoice,LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        val presets=section("One-tap presets")
        presets.addView(action("Crystal"){update(settings.copy(volumeTheme=2,matchMixer=true,glassStrength=1,refractionPercent=140,liquidBlur=false,safeGlass=false,glowStyle=0,fillColor=0xfffafaf8.toInt(),iconColor=0,cyan=false,glassTint=0,customGlow=0,reflectionPercent=115,rimPercent=110,depthPercent=100,tintPercent=100))},LinearLayout.LayoutParams(-1,dp(46)))
        presets.addView(action("Aurora glass"){update(settings.copy(volumeTheme=2,matchMixer=true,glassStrength=1,refractionPercent=125,liquidBlur=false,safeGlass=false,glowStyle=2,glowIntensity=85,fillColor=0xffe6f4ff.toInt(),iconColor=0,cyan=false,glassTint=0xff344a84.toInt(),customGlow=0,reflectionPercent=120,rimPercent=130,depthPercent=100,tintPercent=65))},LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        presets.addView(action("Minimal glass"){update(settings.copy(volumeTheme=2,matchMixer=true,glassStrength=0,refractionPercent=75,liquidBlur=false,safeGlass=false,glowStyle=0,fillColor=0xfffafaf8.toInt(),iconColor=0,cyan=false,glassTint=0,customGlow=0,reflectionPercent=70,rimPercent=65,depthPercent=80,tintPercent=70))},LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        val optics=section("Glass & blur customization")
        opticsPreview=PositionPreview(this,false){}
        optics.addView(opticsPreview,LinearLayout.LayoutParams(-1,dp(176)))
        optics.addView(action("Play glass animation"){opticsPreview.playDemo()},LinearLayout.LayoutParams(-1,dp(44)).apply{bottomMargin=dp(12)})
        refractionLabel=text("Refraction",13f,0xffc7d1df.toInt())
        optics.addView(refractionLabel)
        fun tuningSlider(maximum:Int,description:String,change:(Int)->Unit)=GlassSeekBar(this).apply{
            max=maximum;contentDescription=tr(description)
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(bar:SeekBar?,progress:Int,fromUser:Boolean){if(fromUser && !updating)change(progress)}
                override fun onStartTrackingTouch(bar:SeekBar?){}
                override fun onStopTrackingTouch(bar:SeekBar?){}
            })
        }
        refractionSlider=tuningSlider(200,"Liquid Glass refraction"){update(settings.copy(refractionPercent=it),false)}
        optics.addView(refractionSlider,LinearLayout.LayoutParams(-1,dp(44)))
        liquidBlur=Switch(this).apply{
            text=tr("Blur behind Liquid Glass");setTextColor(Color.WHITE)
            setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(liquidBlur=checked))}
        }
        optics.addView(liquidBlur,LinearLayout.LayoutParams(-1,dp(48)))
        blurRadiusLabel=text("Blur radius",13f,0xffc7d1df.toInt())
        optics.addView(blurRadiusLabel)
        blurRadiusSlider=tuningSlider(40,"Volume blur radius"){update(settings.copy(blurRadiusDp=it),false)}
        optics.addView(blurRadiusSlider,LinearLayout.LayoutParams(-1,dp(44)))
        val extraNames=listOf("Reflection","Rim brightness","Shadow depth","Tint strength")
        for(i in extraNames.indices){
            val label=text(extraNames[i],13f,0xffc7d1df.toInt());extraLabels.add(label);optics.addView(label,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8)})
            val slider=tuningSlider(200,extraNames[i]){value->update(when(i){0->settings.copy(reflectionPercent=value);1->settings.copy(rimPercent=value);2->settings.copy(depthPercent=value);else->settings.copy(tintPercent=value)},false)}
            extraSliders.add(slider);optics.addView(slider,LinearLayout.LayoutParams(-1,dp(46)))
        }
        optics.addView(text("Blur radius applies to Live Blur, Frosted and optional Liquid Glass blur. Higher blur can affect performance. Refraction follows your Soft / Heavy preset.",12f,0xffaab7ca.toInt()))
        optics.addView(action("Reset glass & blur"){update(settings.copy(refractionPercent=100,blurRadiusDp=10,liquidBlur=false,reflectionPercent=100,rimPercent=100,depthPercent=100,tintPercent=100))},LinearLayout.LayoutParams(-1,dp(44)).apply{topMargin=dp(8)})
        val colors=section("Colors")
        fillButton=action("Bar fill"){chooseColor("Bar fill",settings.fillColor,VolumePalette.defaultFill){update(settings.copy(fillColor=it))}}
        iconButton=action("Icons"){chooseColor("Icon color",settings.iconColor,0){update(settings.copy(iconColor=it,cyan=false))}}
        tintButton=action("Glass tint"){chooseColor("Liquid Glass tint",settings.glassTint,0){update(settings.copy(glassTint=it))}}
        glowButton=action("Glow color"){chooseColor("Edge glow color",settings.customGlow,0){update(settings.copy(customGlow=it,glowStyle=if(settings.glowStyle==0 && it!=0)1 else settings.glowStyle))}}
        listOf(fillButton,iconButton,tintButton,glowButton).forEach{colors.addView(it,LinearLayout.LayoutParams(-1,dp(46)).apply{bottomMargin=dp(5)})}
        colors.addView(action("Reset colors"){update(settings.copy(fillColor=VolumePalette.defaultFill,iconColor=0,glassTint=0,customGlow=0,cyan=false))},LinearLayout.LayoutParams(-1,dp(44)))
        safeGlass=Switch(this).apply{text=tr("Glass compatibility mode");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(safeGlass=checked))}}
        optics.addView(safeGlass,LinearLayout.LayoutParams(-1,dp(48)))
        optics.addView(text("Standard bars and mixer only. Does not turn off Exact Landscape Glass. Use Landscape liquid fill in Layout & motion to switch off that lens.",12f,0xffaab7ca.toInt()))
        val lighting=section("Edge glow")
        glowChoice=GlassChoice(this,listOf("Off","Ice","Aurora")){update(settings.copy(glowStyle=it))}
        lighting.addView(glowChoice,LinearLayout.LayoutParams(-1,dp(46)))
        glowLabel=text("Glow intensity",13f,0xffc7d1df.toInt())
        lighting.addView(glowLabel,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})
        glowSlider=tuningSlider(100,"Glow intensity"){update(settings.copy(glowIntensity=it),false)}
        lighting.addView(glowSlider,LinearLayout.LayoutParams(-1,dp(44)))
        lighting.addView(text("Sound Assistant-inspired lighting follows the spring, volume level and shrinking edge rail. Works with all materials.",12f,0xffaab7ca.toInt()))
        val position=section("Volume preview")
        previewLandscape=savedInstanceState?.getBoolean("preview_landscape") ?: (resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE)
        previewOrientation=GlassChoice(this,listOf("Portrait","Landscape")){if(!updating){previewLandscape=it==1;render(false)}}
        position.addView(previewOrientation,LinearLayout.LayoutParams(-1,dp(44)).apply{bottomMargin=dp(8)})
        portraitAxis=GlassChoice(this,listOf("Vertical","Horizontal")){index->
            if(!updating && !previewLandscape){
                update(settings.copy(portraitBarStyle=if(index==1)4 else 0,
                    portraitExtras=settings.portraitExtras and HudExtras.ISLAND.inv()),false)
            }
        }
        portraitAxis.contentDescription="Portrait volume bar layout"
        position.addView(portraitAxis,LinearLayout.LayoutParams(-1,dp(46)).apply{bottomMargin=dp(8)})
        position.addView(text("Drag the bar to move it.",12f,0xffaab7ca.toInt()),LinearLayout.LayoutParams(-1,-2))
        preview=PositionPreview(this){next->
            val changed=if(!previewSettings().horizontalBar)settings.copy(right=next.right,height=next.height)
            else if(previewLandscape)settings.copy(landscapeX=next.landscapeX,landscapeY=next.landscapeY)
            else settings.copy(portraitX=next.landscapeX,portraitY=next.landscapeY)
            update(changed,false)
        }
        position.addView(preview,LinearLayout.LayoutParams(-1,dp(238)))
        portraitScaleLabel=text("Panel size",13f,0xffc7d1df.toInt())
        portraitScaleBar=tuningSlider(PanelSize.MAX-PanelSize.MIN,"Portrait panel size"){
            update(settings.copy(portraitScale=it+PanelSize.MIN),false)
        }
        portraitSizePresets=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        listOf(PanelSize.MIN,40,PanelSize.DEFAULT).forEachIndexed{i,percent->
            val preset=action("$percent%"){update(settings.copy(portraitScale=percent),false)}
            preset.tag=percent
            preset.setPadding(dp(3),0,dp(3),0)
            portraitSizePresets.addView(preset,LinearLayout.LayoutParams(0,dp(48),1f).apply{if(i>0)marginStart=dp(6)})
        }
        position.addView(portraitScaleLabel,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8)})
        position.addView(portraitScaleBar,LinearLayout.LayoutParams(-1,dp(48)))
        position.addView(portraitSizePresets,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(4)})
        val demo=action("Play animation"){preview.playDemo()}
        position.addView(demo,LinearLayout.LayoutParams(-1,dp(44)).apply{topMargin=dp(8)})
        side=GlassChoice(this,listOf("Left","Right")){if(!updating)update(settings.copy(right=it==1))}
        position.addView(side,LinearLayout.LayoutParams(-1,dp(44)).apply{topMargin=dp(12)})
        landscapeSide=GlassChoice(this,listOf("Left","Center","Right")){if(!updating)update(horizontalPosition(it/2f))}
        position.addView(landscapeSide,LinearLayout.LayoutParams(-1,dp(44)).apply{topMargin=dp(12)})
        landscapeXLabel=text("Horizontal position",13f,0xffc7d1df.toInt())
        position.addView(landscapeXLabel,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(10)})
        landscapeX=GlassSeekBar(this).apply{
            max=100;contentDescription=tr("Horizontal position")
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(bar:SeekBar?,progress:Int,fromUser:Boolean){if(fromUser&&!updating)update(horizontalPosition(progress/100f),false)}
                override fun onStartTrackingTouch(bar:SeekBar?){}
                override fun onStopTrackingTouch(bar:SeekBar?){}
            })
        }
        position.addView(landscapeX,LinearLayout.LayoutParams(-1,dp(48)))
        position.addView(text("Vertical position",13f,0xffc7d1df.toInt()),LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})
        height=GlassSeekBar(this).apply{
            max=100;contentDescription=tr("Vertical position")
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(bar:SeekBar?,progress:Int,fromUser:Boolean){if(fromUser&&!updating)update(verticalPosition(progress/100f),false)}
                override fun onStartTrackingTouch(bar:SeekBar?){}
                override fun onStopTrackingTouch(bar:SeekBar?){}
            })
        }
        position.addView(height,LinearLayout.LayoutParams(-1,dp(48)))
        val portraitLayout=section("Portrait volume style")
        portraitStyleGroup=portraitLayout
        portraitStyle=GlassChoice(this,listOf("Default capsule","Stacked glass","Classic horizontal","Custom")){if(!updating)changeBarStyle(false,it)}
        portraitLayout.addView(portraitStyle,LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        portraitLayout.addView(text("Default capsule uses Liquid Glass. It shrinks to a thin bar after a pause. Hold the thin bar to expand it. Adjust Panel size under Volume preview. Choose Custom for the previous style.",12f,0xffaab7ca.toInt()),LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(10)})
        val landscapeLayout=section("Standard landscape style")
        landscapeStyleGroup=landscapeLayout
        barStyle=GlassChoice(this,listOf("Default capsule","Stacked glass","Classic horizontal")){if(!updating && !editingExactLandscape())changeBarStyle(true,it)}
        landscapeLayout.addView(barStyle,LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        landscapeLayout.addView(text("Used when Exact Landscape Glass is off. Your selected standard style stays saved.",12f,0xffaab7ca.toInt()))
        val behavior=section("Shared volume behavior")
        val landscapeExact=section("Exact Landscape Glass")
        landscapeGlassGroup=landscapeExact
        exactLandscapeSwitch=Switch(this).apply{text=tr("Enable Exact Landscape Glass");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating){previewLandscape=true;update(settings.copy(exactLandscapeMode=checked))}}}
        landscapeExact.addView(exactLandscapeSwitch,LinearLayout.LayoutParams(-1,dp(54)))
        landscapeExact.addView(text("The track, fill and output button use the default portrait glass tint and a sharp backdrop.",12f,0xffaab7ca.toInt()))
        landscapeExact.addView(text("Turn on both Live backdrop and Liquid fill to see the background bend inside the filled part. These controls affect landscape only.",12f,0xffaab7ca.toInt()))
        landscapeExact.addView(action("Advanced landscape lens"){showPage(6,true)},LinearLayout.LayoutParams(-1,dp(46)))
        landscapeExact.addView(action("Restore live Liquid Glass"){update(settings.copy(exactLandscapeMode=true,landscapeLiveBlur=true,landscapeLiquidFill=true,landscapeGlassIntensity=100,landscapeReflectionStrength=100))},LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        val glassHints=listOf("Sample the screen behind the landscape bar.","Bend the background inside the filled portion only.","Show the separate audio output button on the right.","Show the small text beside the bar.","Show the current volume as a number inside the bar.")
        listOf("Landscape live backdrop","Landscape liquid fill","Show floating output button","Show Volume / Slider label","Show volume number").forEachIndexed{i,name->
            val toggle=Switch(this).apply{text=tr(name);setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(when(i){0->settings.copy(landscapeLiveBlur=checked);1->settings.copy(landscapeLiquidFill=checked);2->settings.copy(landscapeShowRouteButton=checked);3->settings.copy(landscapeShowLabel=checked);else->settings.copy(landscapeShowNumber=checked)})}}
            landscapeOptionSwitches.add(toggle);landscapeExact.addView(toggle,LinearLayout.LayoutParams(-1,dp(52)))
            landscapeExact.addView(text(glassHints[i],12f,0xffaab7ca.toInt()),LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
        }
        listOf("Landscape glass intensity","Landscape reflection strength").forEachIndexed{i,name->
            val label=text(name,13f,0xffc7d1df.toInt());landscapeOptionLabels.add(label);landscapeExact.addView(label,LinearLayout.LayoutParams(-1,-2))
            val slider=tuningSlider(200,name){value->update(if(i==0)settings.copy(landscapeGlassIntensity=value)else settings.copy(landscapeReflectionStrength=value),false)}
            landscapeOptionSliders.add(slider);landscapeExact.addView(slider,LinearLayout.LayoutParams(-1,dp(46)))
        }
        landscapeReferencePreview=PositionPreview(this,true,volumeDemo=true){}
        landscapeExact.addView(landscapeReferencePreview,LinearLayout.LayoutParams(-1,dp(200)))
        landscapeExact.addView(text("Optical calibration scene · drag across the light/dark boundary. A working lens bends the scene inside the fill. This preview uses the same renderer; real screen capture runs only in the system HUD.",12f,0xffaab7ca.toInt()))
        landscapeExact.addView(action("Test real volume HUD"){val audio=getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager;audio.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC,android.media.AudioManager.ADJUST_SAME,android.media.AudioManager.FLAG_SHOW_UI)},LinearLayout.LayoutParams(-1,dp(48)))
        landscapeExact.addView(action("Play animation"){landscapeReferencePreview.playDemo()},LinearLayout.LayoutParams(-1,dp(48)))
        startup=GlassChoice(this,listOf("Thin first","Full first")){update(settings.copy(thinFirst=it==0))}
        behavior.addView(startup,LinearLayout.LayoutParams(-1,dp(45)))
        keepFull=Switch(this).apply{text=tr("Always full capsule");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(keepFull=checked))}}
        showPercent=Switch(this).apply{text=tr("Volume percentage");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(showPercent=checked))}}
        stepHaptics=Switch(this).apply{text=tr("Volume step haptics");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(stepHaptics=checked))}}
        batteryGlass=Switch(this).apply{text=tr("Battery-friendly glass");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(batteryGlass=checked))}}
        listOf(keepFull,showPercent,stepHaptics,batteryGlass).forEach{behavior.addView(it,LinearLayout.LayoutParams(-1,dp(52)))}
        standardBehaviorRows.addAll(listOf(startup,keepFull,showPercent))
        behavior.addView(text("Reduces backdrop sampling, not display refresh.",12f,0xffaab7ca.toInt()))
        behavior.addView(text("Panel visibility time",13f,0xffc7d1df.toInt()),LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})
        hudDuration=GlassChoice(this,listOf("Default","3 seconds","5 seconds")){update(settings.copy(hudDuration=it))}
        behavior.addView(hudDuration,LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        cyan=Switch(this).apply{
            text=tr("Cyan icons (all volume controls)");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(cyan=checked))}
        }
        behavior.addView(cyan,LinearLayout.LayoutParams(-1,dp(48)).apply{topMargin=dp(5)})
        mediaDuringCalls=Switch(this).apply{
            text=tr("Media volume during calls");setTextColor(Color.WHITE)
            setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(mediaDuringCalls=checked))}
        }
        behavior.addView(mediaDuringCalls,LinearLayout.LayoutParams(-1,dp(52)))
        val callHint=text("Adds a separate Media slider to the expanded mixer when call volume is active.",12f,0xffaab7ca.toInt())
        behavior.addView(callHint)
        val exact=section("Exact iOS Bar")
        standardExactGroup=exact
        exactIosSwitch=Switch(this).apply{text=tr("Exact iOS Bar");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(if(previewLandscape)settings.copy(exactIosBar=checked) else settings.copy(portraitReference=checked))}}
        exact.addView(exactIosSwitch,LinearLayout.LayoutParams(-1,dp(52)))
        exactMaterialChoice=GlassChoice(this,listOf("Liquid Glass","Blur")){if(!updating)update(if(previewLandscape)settings.copy(exactMaterial=it) else settings.copy(portraitMaterial=it))}
        exact.addView(exactMaterialChoice,LinearLayout.LayoutParams(-1,dp(46)))
        exact.addView(text("This optional profile changes the shape and motion for the selected orientation.",12f,0xffaab7ca.toInt()),LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8)})
        exact.addView(action("Animation studio"){showPage(6,true)},LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        val ios=section("Optional iOS refinements")
        compactSizeSwitch=Switch(this).apply{text=tr("Compact panel dimensions");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(compactSize=checked))}}
        ios.addView(compactSizeSwitch,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(4)});compactSizeSwitch.minHeight=dp(52)
        bodyRefractionSwitch=Switch(this).apply{text=tr("Full-surface refraction");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(bodyRefraction=checked))}}
        ios.addView(bodyRefractionSwitch,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(4)});bodyRefractionSwitch.minHeight=dp(52)
        fluidMotionSwitch=Switch(this).apply{text=tr("Fluid iOS springs");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(fluidMotion=checked))}}
        ios.addView(fluidMotionSwitch,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(4)});fluidMotionSwitch.minHeight=dp(52)
        holdExpandSwitch=Switch(this).apply{text=tr("Hold thin bar to expand");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(holdExpand=checked))}}
        ios.addView(holdExpandSwitch,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(4)});holdExpandSwitch.minHeight=dp(52)
        volumeTitleSwitch=Switch(this).apply{text=tr("Volume label on expansion");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(volumeTitle=checked))}}
        ios.addView(volumeTitleSwitch,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(4)});volumeTitleSwitch.minHeight=dp(52)
        pressDepthSwitch=Switch(this).apply{text=tr("Hardware button depth effect");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(pressDepth=checked))}}
        ios.addView(pressDepthSwitch,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(4)});pressDepthSwitch.minHeight=dp(52)
        darkRimSwitch=Switch(this).apply{text=tr("Subtle dark border");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(darkRim=checked))}}
        ios.addView(darkRimSwitch,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(4)});darkRimSwitch.minHeight=dp(52)
        val enableRefinements=action("Enable all refinements"){update(settings.copy(compactSize=true,bodyRefraction=true,fluidMotion=true,holdExpand=true,volumeTitle=true,pressDepth=true,darkRim=true))}
        val disableRefinements=action("Disable all refinements"){update(settings.copy(compactSize=false,bodyRefraction=false,fluidMotion=false,holdExpand=false,volumeTitle=false,pressDepth=false,darkRim=false))}
        ios.addView(enableRefinements,LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        ios.addView(disableRefinements,LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        standardRefinementRows.addAll(listOf(bodyRefractionSwitch,holdExpandSwitch,volumeTitleSwitch,darkRimSwitch,enableRefinements,disableRefinements))
        val animations=section("Animation style")
        motion=GlassChoice(this,listOf("Classic","Wave","Particles")){update(settings.copy(motion=it));preview.playDemo()}
        animations.addView(motion,LinearLayout.LayoutParams(-1,dp(48)))
        animations.addView(action("Animation studio"){showPage(6,true)},LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        val studio=section("Animation studio")
        studio.addView(text("Preview uses the real capsule renderer. No device volume is changed.",12f,0xffaab7ca.toInt()))
        motionSandboxFrame=FrameLayout(this).apply{background=shape(0xff29374b.toInt(),20);clipChildren=true;clipToPadding=true}
        motionSandbox=CapsuleView(this,sandboxLevel,{value->sandboxLevel=value;motionSandbox.syncActualVolume(value)},{},{})
        motionSandbox.markHandedOff()
        motionSandbox.setOnTouchListener{v,event->
            val handled=motionSandbox.handle(event)
            if(event.actionMasked==MotionEvent.ACTION_DOWN && handled)v.parent?.requestDisallowInterceptTouchEvent(true)
            if(event.actionMasked==MotionEvent.ACTION_UP || event.actionMasked==MotionEvent.ACTION_CANCEL)v.parent?.requestDisallowInterceptTouchEvent(false)
            handled
        }
        motionSandbox.addOnLayoutChangeListener{_,_,_,_,_,_,_,_,_->if(currentPage==6)bindSandboxBackdrop()}
        motionSandboxFrame.addOnLayoutChangeListener{_,_,_,_,_,_,_,_,_->if(currentPage==6)bindSandboxBackdrop()}
        motionSandboxFrame.addView(motionSandbox,FrameLayout.LayoutParams(dp(100),dp(230),Gravity.CENTER))
        studio.addView(motionSandboxFrame,LinearLayout.LayoutParams(-1,dp(274)).apply{topMargin=dp(10)})
        studio.addView(action("Switch preview orientation"){previewLandscape=!previewLandscape;render(false);motionSandbox.open(false)},LinearLayout.LayoutParams(-1,dp(44)))
        fun sandboxRow(first:String,second:String,one:()->Unit,two:()->Unit){
            val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
            row.addView(action(first,one),LinearLayout.LayoutParams(0,dp(44),1f))
            row.addView(action(second,two),LinearLayout.LayoutParams(0,dp(44),1f).apply{marginStart=dp(6)})
            studio.addView(row,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(6)})
        }
        sandboxRow("Open panel","Close panel",{motionSandbox.open(false)},{motionSandbox.collapse()})
        sandboxRow("Volume up","Volume down",{sandboxLevel=(sandboxLevel+.15f).coerceAtMost(1f);motionSandbox.reopen();motionSandbox.hardwarePress();motionSandbox.setVolume(sandboxLevel)},{sandboxLevel=(sandboxLevel-.15f).coerceAtLeast(0f);motionSandbox.reopen();motionSandbox.hardwarePress();motionSandbox.setVolume(sandboxLevel)})
        sandboxRow("Expand panel","Shrink panel",{motionSandbox.previewExpansion(true)},{motionSandbox.previewExpansion(false)})
        val advanced=section("Advanced motion")
        customMotionSwitch=Switch(this).apply{text=tr("Custom animation controls");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(customMotion=checked))}}
        advanced.addView(customMotionSwitch,LinearLayout.LayoutParams(-1,dp(52)))
        advanced.addView(text("100% preserves original motion. Lower speed is slower; lower damping is bouncier.",12f,0xffaab7ca.toInt()))
        motionLabels.add(text("Opening speed",13f,0xffc7d1df.toInt()).also{advanced.addView(it,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})})
        motionSliders.add(tuningSlider(100,"Opening speed"){update(settings.copy(openSpeed=it+50),false)}.also{advanced.addView(it,LinearLayout.LayoutParams(-1,dp(43)))})
        motionLabels.add(text("Closing speed",13f,0xffc7d1df.toInt()).also{advanced.addView(it,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})})
        motionSliders.add(tuningSlider(100,"Closing speed"){update(settings.copy(closeSpeed=it+50),false)}.also{advanced.addView(it,LinearLayout.LayoutParams(-1,dp(43)))})
        motionLabels.add(text("Expansion speed",13f,0xffc7d1df.toInt()).also{advanced.addView(it,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})})
        motionSliders.add(tuningSlider(100,"Expansion speed"){update(settings.copy(expandSpeed=it+50),false)}.also{advanced.addView(it,LinearLayout.LayoutParams(-1,dp(43)))})
        motionLabels.add(text("Shrinking speed",13f,0xffc7d1df.toInt()).also{advanced.addView(it,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})})
        motionSliders.add(tuningSlider(100,"Shrinking speed"){update(settings.copy(shrinkSpeed=it+50),false)}.also{advanced.addView(it,LinearLayout.LayoutParams(-1,dp(43)))})
        motionLabels.add(text("Volume fill speed",13f,0xffc7d1df.toInt()).also{advanced.addView(it,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})})
        motionSliders.add(tuningSlider(100,"Volume fill speed"){update(settings.copy(fillSpeed=it+50),false)}.also{advanced.addView(it,LinearLayout.LayoutParams(-1,dp(43)))})
        motionLabels.add(text("Spring damping",13f,0xffc7d1df.toInt()).also{advanced.addView(it,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})})
        motionSliders.add(tuningSlider(55,"Spring damping"){update(settings.copy(springDamping=it+75),false)}.also{advanced.addView(it,LinearLayout.LayoutParams(-1,dp(43)))})
        motionLabels.add(text("Stretch return speed",13f,0xffc7d1df.toInt()).also{advanced.addView(it,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})})
        motionSliders.add(tuningSlider(100,"Stretch return speed"){update(settings.copy(stretchSpeed=it+50),false)}.also{advanced.addView(it,LinearLayout.LayoutParams(-1,dp(43)))})
        motionLabels.add(text("Stretch strength",13f,0xffc7d1df.toInt()).also{advanced.addView(it,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})})
        motionSliders.add(tuningSlider(150,"Stretch strength"){update(settings.copy(stretchAmount=it+0),false)}.also{advanced.addView(it,LinearLayout.LayoutParams(-1,dp(43)))})
        motionLabels.add(text("Liquid wave intensity",13f,0xffc7d1df.toInt()).also{advanced.addView(it,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})})
        motionSliders.add(tuningSlider(150,"Liquid wave intensity"){update(settings.copy(waveAmount=it+0),false)}.also{advanced.addView(it,LinearLayout.LayoutParams(-1,dp(43)))})
        motionLabels.add(text("Button press strength",13f,0xffc7d1df.toInt()).also{advanced.addView(it,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})})
        motionSliders.add(tuningSlider(150,"Button press strength"){update(settings.copy(pressAmount=it+0),false)}.also{advanced.addView(it,LinearLayout.LayoutParams(-1,dp(43)))})
        val featureProfiles=section("Orientation feature presets")
        featureProfiles.addView(text("Choose the orientation you want to edit. These switches do not change the other orientation.",13f,0xffaab7ca.toInt()))
        featureOrientation=text("Portrait",16f,Color.WHITE,true);featureProfiles.addView(featureOrientation)
        val featureButtons=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        featureButtons.addView(action("Portrait"){previewLandscape=false;render(false)},LinearLayout.LayoutParams(0,dp(48),1f))
        featureButtons.addView(action("Landscape"){previewLandscape=true;render(false)},LinearLayout.LayoutParams(0,dp(48),1f))
        featureProfiles.addView(featureButtons,LinearLayout.LayoutParams(-1,-2))
        featureProfiles.addView(text("Presets replace only the extra feature switches for this orientation. Your glass settings are kept.",12f,0xffaab7ca.toInt()))
        featureProfiles.addView(action("Original appearance"){update(settings.withOrientationExtras(previewLandscape,0))},LinearLayout.LayoutParams(-1,dp(46)))
        featureProfiles.addView(action("Animated glass preset"){update(settings.withOrientationExtras(previewLandscape,HudExtras.ANIMATED))},LinearLayout.LayoutParams(-1,dp(46)))
        featureProfiles.addView(action("Battery saver preset"){update(settings.withOrientationExtras(previewLandscape,HudExtras.ECO))},LinearLayout.LayoutParams(-1,dp(46)))
        val featureHints=listOf(
            "Smoothly changes the speaker waves and mute symbol.",
            "Shows a small curved press effect when the bar is next to a screen edge.",
            "Lets the filled glass shrink more gently when volume reaches zero.",
            "Replaces this orientation's bar with a small black pill at the top. Turn off to restore your saved style.",
            "Shows a short Bluetooth badge when the active audio route changes while the bar is open.",
            "Tap the slider twice quickly to mute media. Tap twice again to restore the previous volume. Does not affect calls or alarms.",
            "Darkens bright areas of the reference landscape glass to make the number easier to read.",
            "Reduces capture frequency and optical sampling. Glass detail may be lower; display refresh rate is unchanged."
        )
        listOf("Animated speaker","Screen-edge press (when edge anchored)","Liquid mute motion","Dynamic Island volume HUD","Bluetooth route animation","Double tap to mute / restore (media)","Adaptive glass contrast","Efficient glass rendering").forEachIndexed{i,name->
            val toggle=Switch(this).apply{text=tr(name);setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating){
                val old=settings.orientationExtras(previewLandscape);val bit=1 shl i
                update(settings.withOrientationExtras(previewLandscape,if(checked)old or bit else old and bit.inv()))
            }}}
            extraSwitches.add(toggle);featureProfiles.addView(toggle,LinearLayout.LayoutParams(-1,dp(52)))
            featureProfiles.addView(text(featureHints[i],12f,0xffaab7ca.toInt()),LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(10)})
        }
        val advancedLens=section("Advanced landscape lens")
        advancedLens.addView(text("Adjust the primary reference shader. 100% preserves the original lens. Efficient rendering reduces chromatic sampling; fallback shaders retain their own tuning.",12f,0xffaab7ca.toInt()))
        val lensHints=listOf("How far background details bend through the glass.","How clearly the background can be seen inside the lens.","How much color separation appears along the refracted edges.","How strongly the curved lens displaces the background.")
        listOf("Refraction strength","Glass clarity","Chromatic dispersion","Optical depth").forEachIndexed{i,name->
            val label=text(name,13f,0xffc7d1df.toInt());lensLabels.add(label);advancedLens.addView(label)
            val slider=tuningSlider(if(i==0 || i==3)150 else 200,name){v->update(when(i){
                0->settings.copy(landscapeRefraction=v);1->settings.copy(landscapeClarity=v);2->settings.copy(landscapeDispersion=v);else->settings.copy(landscapeDepth=v)
            },false)}
            lensSliders.add(slider);advancedLens.addView(slider,LinearLayout.LayoutParams(-1,dp(46)))
            advancedLens.addView(text(lensHints[i],12f,0xffaab7ca.toInt()),LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
        }
        advancedLens.addView(action("Reset reference optics"){update(settings.copy(landscapeRefraction=100,landscapeClarity=100,landscapeDispersion=100,landscapeDepth=100))},LinearLayout.LayoutParams(-1,dp(46)))
        val motionPresets=section("Motion presets")
        motionPresets.addView(action("Smooth motion"){update(settings.copy(customMotion=true,openSpeed=85,closeSpeed=90,expandSpeed=85,shrinkSpeed=90,fillSpeed=85,springDamping=110,stretchSpeed=85,stretchAmount=75,waveAmount=80,pressAmount=85))},LinearLayout.LayoutParams(-1,dp(46)))
        motionPresets.addView(action("Snappy motion"){update(settings.copy(customMotion=true,openSpeed=135,closeSpeed=135,expandSpeed=130,shrinkSpeed=135,fillSpeed=135,springDamping=110,stretchSpeed=135,stretchAmount=80,waveAmount=70,pressAmount=100))},LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        motionPresets.addView(action("Bouncy motion"){update(settings.copy(customMotion=true,openSpeed=100,closeSpeed=100,expandSpeed=95,shrinkSpeed=95,fillSpeed=95,springDamping=80,stretchSpeed=90,stretchAmount=140,waveAmount=130,pressAmount=125))},LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        motionPresets.addView(action("Reset motion controls"){update(settings.copy(customMotion=false,openSpeed=100,closeSpeed=100,expandSpeed=100,shrinkSpeed=100,fillSpeed=100,springDamping=100,stretchSpeed=100,stretchAmount=100,waveAmount=100,pressAmount=100))},LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        val visibility=section("Mixer controls")
        lockscreenBar=Switch(this).apply{text=tr("Custom bar on lock screen");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(lockscreenBar=checked))}}
        visibility.addView(lockscreenBar,LinearLayout.LayoutParams(-1,dp(52)))
        visibility.addView(text("Uses the existing Samsung volume window. Live screen sampling and the expanded mixer stay off while locked.",12f,0xffaab7ca.toInt()))
        showTabs=Switch(this).apply{text=tr("System / Apps tabs");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(showMixerTabs=checked))}}
        showSystem=Switch(this).apply{text=tr("Horizontal System volume");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(showSystemVolume=checked))}}
        showModes=Switch(this).apply{text=tr("Sound / Vibrate / Silent");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(showSoundModes=checked))}}
        listOf(showTabs,showSystem,showModes).forEach{visibility.addView(it,LinearLayout.LayoutParams(-1,dp(49)))}
        visibility.addView(text("System volume stays horizontal below the capsules. Hidden controls reduce the panel size.",12f,0xffaab7ca.toInt()))
        val apps=section("Individual app volume")
        appsEnabled=Switch(this).apply{
            text=tr("Enable app volume");setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->if(!updating)update(settings.copy(appVolume=checked,showMixerTabs=checked || settings.showMixerTabs))}
        }
        apps.addView(appsEnabled,LinearLayout.LayoutParams(-1,dp(48)))
        chooseApps=action("Choose apps"){pickApps()}
        apps.addView(chooseApps,LinearLayout.LayoutParams(-1,dp(44)))
        val about=section("About")
        about.addView(action("Setup & diagnostics"){flushSettings();welcome?.dismiss();welcome=WelcomeFlow(this);welcome?.setup()},LinearLayout.LayoutParams(-1,dp(48)).apply{bottomMargin=dp(8)})
        about.addView(action("Language"){UiText.choose(this)},LinearLayout.LayoutParams(-1,dp(48)).apply{bottomMargin=dp(8)})
        about.addView(text("1.5.0-beta",14f,0xffb8eaff.toInt()),LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(10)})
        about.addView(text(FeatureHelp.help(this,"Safety"),13f,0xffc8d3e3.toInt()),LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(12)})
        about.addView(action("Telegram · @s23_hype"){WelcomeFlow.openChannel(this)},LinearLayout.LayoutParams(-1,dp(46)))
        about.addView(action("Privacy information"){welcome?.dismiss();welcome=WelcomeFlow(this);welcome?.show(true)},LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        about.addView(action("Open source licenses"){showLicenses()},LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)})
        footer=text("Made by s23_hype",11f,0xffaab7ca.toInt()).apply{gravity=Gravity.CENTER}
        body.addView(footer,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(20)})
        // Keep stable page IDs for restored activities. Only attach everyday controls.
        fun essentials(group:LinearLayout,title:String,vararg rows:View){
            group.removeAllViews()
            group.addView(text(title,20f,Color.WHITE,true),LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
            for(row in rows){
                (row.parent as? android.view.ViewGroup)?.removeView(row)
                group.addView(row)
            }
        }
        essentials(portraitLayout,"Startup",startup,keepFull)
        essentials(landscapeExact,"Landscape",landscapeOptionSwitches[2],landscapeOptionSwitches[4])
        essentials(behavior,"Timing & feedback",text("Panel visibility time",13f,0xffc7d1df.toInt()),
            hudDuration,stepHaptics,lockscreenBar,
            text("Live screen sampling and the mixer stay off while locked.",12f,0xffaab7ca.toInt()))
        essentials(visibility,"Mixer controls",showSystem,showModes,mediaDuringCalls,callHint)
        pageGroups[3]=mutableListOf(position,portraitLayout,landscapeExact,behavior)
        pageGroups[4]=mutableListOf(visibility,apps)
        pageGroups[5]=mutableListOf(about)
        val activePanels=pageGroups.values.flatten().toSet()
        panels.filterNot{it in activePanels}.forEach{body.removeView(it);glassViews.remove(it)}
        panels.retainAll{it in activePanels}
        body.removeView(behavior)
        body.addView(behavior,body.indexOfChild(landscapeExact)+1)
        onBackInvokedDispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT){if(currentPage!=0 || pendingPage!=null)showPage(0,true)else finish()}
        for(choice in listOf(themeChoice,sliderChoice,backgroundChoice,strengthChoice,side,landscapeSide,startup,barStyle,portraitStyle,portraitAxis,previewOrientation,motion,glowChoice,hudDuration,exactMaterialChoice)){
            glassViews.add(choice)
        }
        // Allow translated switches to wrap instead of clipping fixed-height rows.
        fun fitLabels(v:View){
            if(v is Switch){
                v.minHeight=dp(54)
                AmoledGlass.styleSwitch(v)
                AppMotion.press(v,.985f)
                v.layoutParams=v.layoutParams.apply{height=android.view.ViewGroup.LayoutParams.WRAP_CONTENT}
                v.setPaddingRelative(v.paddingStart,dp(9),v.paddingEnd,dp(9))
            }
            if(v is android.view.ViewGroup)for(i in 0 until v.childCount)fitLabels(v.getChildAt(i))
        }
        fitLabels(body)
        setContentView(root);root.requestApplyInsets()
        render(false);applyTheme();showPage(savedInstanceState?.getInt("menu_page",0) ?: 0,false)
        runCatching{window.setBackgroundBlurRadius(0)}
        root.post{
            if(!isDestroyed){welcome=WelcomeFlow(this);welcome?.show(false)}
            if(!entrancePlayed && !isDestroyed){
                entrancePlayed=true
                showPage(currentPage,true)
            }
        }
    }
    override fun onSaveInstanceState(outState:Bundle){outState.putInt("menu_page",currentPage);outState.putBoolean("preview_landscape",previewLandscape);super.onSaveInstanceState(outState)}
    private fun showLicenses(){
        val credits=runCatching{assets.open("licenses/credits.txt").bufferedReader().use{it.readText()}}.getOrDefault("See the source repository for licenses.")
        android.app.AlertDialog.Builder(this,R.style.GlassMotionAlertDialog).setTitle(tr("Open source licenses")).setMessage(credits).setPositiveButton(tr("Close"),null)
            .setNeutralButton("GPLv3"){_,_->licenseText("GPLv3","licenses/gpl-3.0.txt")}
            .setNegativeButton(tr("Apache 2.0")){_,_->licenseText("Apache 2.0","licenses/android_liquid_glass_apache.txt")}.show()
    }
    private fun licenseText(title:String,path:String){
        val content=runCatching{assets.open(path).bufferedReader().use{it.readText()}}.getOrDefault("See the source repository.")
        android.app.AlertDialog.Builder(this,R.style.GlassMotionAlertDialog).setTitle(title).setMessage(content).setPositiveButton(tr("Close"),null).show()
    }
    override fun finish(){
        if(exiting)return
        exiting=true;navigationSerial++;pendingPage=null
        if(::screenScroll.isInitialized)screenScroll.animate().cancel()
        super.finish()
    }
    override fun onResume(){super.onResume();resumeSandbox()}
    override fun onPause(){if(::motionSandbox.isInitialized)motionSandbox.dispose();flushSettings();if(::atmosphere.isInitialized)atmosphere.pauseMotion();if(::preview.isInitialized)preview.stopDemo();if(::landscapeReferencePreview.isInitialized)landscapeReferencePreview.stopDemo();if(::opticsPreview.isInitialized)opticsPreview.stopDemo();super.onPause()}
    override fun onDestroy(){
        navigationSerial++;pendingPage=null
        if(::screenScroll.isInitialized)screenScroll.animate().cancel()
        if(::motionSandbox.isInitialized)motionSandbox.dispose()
        sandboxBackdrop=null;sandboxBlurred=null
        flushSettings();welcome?.dismiss();welcome=null
        themeAnimator?.cancel();if(::atmosphere.isInitialized)atmosphere.pauseMotion()
        blurListener?.let{runCatching{windowManager.removeCrossWindowBlurEnabledListener(it)}}
        super.onDestroy()
    }
}

/** Drawn chevron: geometry is centered independently of font metrics. */
private class MenuChevron(context:Context,private val back:Boolean):View(context){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=0xffd7e5ff.toInt();style=Paint.Style.STROKE;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND}
    private val path=Path()
    override fun onDraw(canvas:Canvas){
        val d=resources.displayMetrics.density
        val x=width*.5f;val y=height*.5f;val sign=(if(back)-1f else 1f)*(if(layoutDirection==View.LAYOUT_DIRECTION_RTL)-1f else 1f)
        p.strokeWidth=2.2f*d;path.reset();path.moveTo(x-sign*3.5f*d,y-6f*d);path.lineTo(x+sign*2.5f*d,y);path.lineTo(x-sign*3.5f*d,y+6f*d);canvas.drawPath(path,p)
    }
}
/** Real buttons remain accessible. A single moving highlight draws behind them. */
private class GlassChoice(context:Context,labels:List<String>,private val changed:(Int)->Unit):LinearLayout(context){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private var current=-1
    private var position=0f
    private var animator:ValueAnimator?=null
    private val d=resources.displayMetrics.density
    private val lens=SettingsLens()
    private val selectedRect=RectF()
    var source:(()->Shader?)?=null
    var material=0f
        set(value){field=value;invalidate()}
    init{
        orientation=HORIZONTAL;setWillNotDraw(false);setPadding((4*d).toInt(),(4*d).toInt(),(4*d).toInt(),(4*d).toInt())
        labels.forEachIndexed{i,label->
            val button=TextView(context).apply{
                text=UiText.tr(context,label);textSize=13f;gravity=Gravity.CENTER;setTextColor(Color.WHITE);includeFontPadding=false;maxLines=2;setPadding((3*d).toInt(),0,(3*d).toInt(),0);setAutoSizeTextTypeUniformWithConfiguration(10,13,1,android.util.TypedValue.COMPLEX_UNIT_SP)
                typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
                isClickable=true;isFocusable=true
                AppMotion.press(this,.91f)
                setOnClickListener{performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);changed(i)}
            }
            addView(button,LayoutParams(0,-1,1f))
        }
        select(0,false)
    }
    fun select(index:Int,animate:Boolean){
        val next=index.coerceIn(0,childCount-1)
        if(next==current && (animate || position==next.toFloat()))return
        current=next
        for(i in 0 until childCount){getChildAt(i).isSelected=i==next;(getChildAt(i) as TextView).setTextColor(if(i==next)Color.WHITE else 0xffb5b6c0.toInt())}
        animator?.cancel()
        if(!animate || !ValueAnimator.areAnimatorsEnabled()){position=next.toFloat();invalidate();return}
        animator=ValueAnimator.ofFloat(position,next.toFloat()).apply{
            duration=320;interpolator=AppMotion.enterCurve
            addUpdateListener{position=it.animatedValue as Float;invalidate()};start()
        }
    }
    override fun onDraw(c:Canvas){
        val radius=17*d
        if(width<=0 || height<=0)return
        p.shader=null;p.color=0x9910172c.toInt();c.drawRoundRect(0f,0f,width.toFloat(),height.toFloat(),radius,radius,p)
        p.style=Paint.Style.STROKE;p.strokeWidth=.75f*d;p.color=0x26ffffff;c.drawRoundRect(d*.5f,d*.5f,width-d*.5f,height-d*.5f,radius,radius,p);p.style=Paint.Style.FILL
        val w=(width-paddingLeft-paddingRight).toFloat()/childCount.coerceAtLeast(1)
        val x=paddingLeft+w*(if(layoutDirection==View.LAYOUT_DIRECTION_RTL)childCount-1-position else position)
        selectedRect.set(x,paddingTop.toFloat(),x+w,height-paddingBottom.toFloat())
        val glass=LinearGradient(selectedRect.left,selectedRect.top,selectedRect.right,selectedRect.bottom,
            intArrayOf(0xff367694.toInt(),0xff243561.toInt(),0xff544885.toInt()),null,Shader.TileMode.CLAMP)
        if(!lens.draw(c,selectedRect,13*d,glass,true)){
            p.color=Color.WHITE;p.shader=glass
            c.drawRoundRect(selectedRect,13*d,13*d,p);p.shader=null
        }
        p.style=Paint.Style.STROKE;p.strokeWidth=.85f*d
        p.shader=LinearGradient(selectedRect.left,selectedRect.top,selectedRect.right,selectedRect.bottom,intArrayOf(0xc8ffffff.toInt(),0x20ffffff,0x65b9c9ee),null,Shader.TileMode.CLAMP)
        p.color=Color.WHITE;c.drawRoundRect(selectedRect,13*d,13*d,p);p.shader=null;p.style=Paint.Style.FILL
        super.onDraw(c)
    }
    override fun onDetachedFromWindow(){animator?.cancel();super.onDetachedFromWindow()}
}

/** Soft moving color fields complement native window blur. No screen capture in the app. */
private class SettingsAtmosphere(context:Context):View(context){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private var phase=0f
    private var material=0f
    private var nativeBlur=false
    var onFrame:(()->Unit)?=null
    private val location=IntArray(2)
    private val targetLocation=IntArray(2)
    fun sourceFor(view:View):Shader?{
        if(width<=0 || height<=0)return null
        getLocationInWindow(location);view.getLocationInWindow(targetLocation)
        val dx=(targetLocation[0]-location[0]).toFloat();val dy=(targetLocation[1]-location[1]).toFloat()
        return scene(dx,dy)
    }
    private fun scene(dx:Float,dy:Float):Shader{
        val angle=phase*2f*PI.toFloat()
        val w=width.toFloat().coerceAtLeast(1f);val h=height.toFloat().coerceAtLeast(1f)
        return LinearGradient(w*(.12f+.10f*sin(angle))-dx,-dy,w*(.88f+.08f*cos(angle))-dx,h-dy,
            intArrayOf(0xff10152f.toInt(),0xff173e65.toInt(),0xff30204f.toInt(),0xff080d20.toInt()),floatArrayOf(0f,.36f,.68f,1f),Shader.TileMode.CLAMP)
    }
    private var animator:ValueAnimator?=null
    private val colors=intArrayOf(0x28355999,0x00355999)
    private val violet=intArrayOf(0x203b2859,0x003b2859)
    fun setMaterial(value:Float,live:Boolean){material=value;nativeBlur=live;invalidate()}
    fun resumeMotion(){
        if(animator!=null)return
        animator=ValueAnimator.ofFloat(0f,1f).apply{
            duration=16000L;repeatCount=ValueAnimator.INFINITE;interpolator=android.view.animation.LinearInterpolator()
            addUpdateListener{phase=it.animatedValue as Float;invalidate();onFrame?.invoke()};start()
        }
    }
    fun pauseMotion(){animator?.cancel();animator=null}
    override fun onDraw(c:Canvas){
        if(material.toInt()==2){
            p.shader=scene(0f,0f);p.alpha=if(nativeBlur)180 else 255;c.drawRect(0f,0f,width.toFloat(),height.toFloat(),p);p.shader=null;return
        }
        if(!nativeBlur)c.drawColor(0xff05070b.toInt())
        val angle=phase*2f*PI.toFloat()
        val w=width.toFloat();val h=height.toFloat();if(w<=0 || h<=0)return
        val r=max(w,h)*.70f
        val x=w*(.24f+.19f*sin(angle));val y=h*(.24f+.12f*cos(angle))
        p.shader=RadialGradient(x,y,r,colors,null,Shader.TileMode.CLAMP)
        p.alpha=if(nativeBlur)(115-30*material).toInt()else 210
        c.drawRect(0f,0f,w,h,p)
        p.shader=RadialGradient(w*(.82f-.14f*cos(angle)),h*(.72f+.08f*sin(angle)),r*.92f,violet,null,Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,w,h,p);p.shader=null
    }
    override fun onDetachedFromWindow(){pauseMotion();super.onDetachedFromWindow()}
}

private class PositionPreview(context:Context,private val interactive:Boolean=true,private val volumeDemo:Boolean=false,private val changed:(VolumeSettings)->Unit):View(context){
    private var settings=VolumeSettings()
    private var landscapeDisplay=false
    private fun previewUnit()=if(landscapeDisplay)minOf(phone.width()/740f,phone.height()/360f)else minOf(phone.width()/360f,phone.height()/740f)
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val phone=RectF()
    private val capsule=RectF()
    private val clip=Path()
    private val speaker=SpeakerGlyph()
    private val islandPreview=IslandVolume()
    private val liquid=LiquidFill()
    private val portraitLens=PortraitGlassLens()
    private val materialLens=LiquidMaterial(resources.displayMetrics.density)
    private val landscapeGlass=LandscapeGlassRenderer(resources.displayMetrics.density)
    private val edgeGlow=EdgeGlow(resources.displayMetrics.density)
    private var side=.0f
    private var vertical=.24f
    private var expansion=1f
    private var level=.55f
    private var stretch=0f
    private var demoHeld=0f
    private var demoReveal=1f
    private var positionAnimator:ValueAnimator?=null
    private var demoAnimator:ValueAnimator?=null
    private var wallpaper:BitmapShader?=null
    private var previewBitmap:Bitmap?=null
    private var blurredWallpaper:BitmapShader?=null
    private var previewBlurRadius=-1
    private val previewBlur=MixerBackdropBlur()
    private fun clearPreview(){wallpaper=null;previewBitmap=null;blurredWallpaper=null;previewBlurRadius=-1}
    private fun previewShader(bitmap:Bitmap):BitmapShader=BitmapShader(bitmap,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP).apply{
        setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
        setLocalMatrix(Matrix().apply{setScale(phone.width()/bitmap.width,phone.height()/bitmap.height);postTranslate(phone.left,phone.top)})
    }
    private fun updatePreviewWallpaper(){
        if(wallpaper==null){
            // Small synthetic texture makes refraction visible without sampling real screen content.
            val bw=if(landscapeDisplay)320 else 160;val bh=if(landscapeDisplay)160 else 320
            val bitmap=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888)
            val canvas=Canvas(bitmap);val brush=Paint(Paint.ANTI_ALIAS_FLAG)
            if(settings.exactLandscapeMode){
                // High-contrast moving calibration scene: actual shader input,
                // not an illustration of the result. A light/dark boundary
                // must bend through the lens as the volume moves.
                canvas.drawColor(0xff96a9b0.toInt())
                brush.color=0xff252729.toInt()
                val edge=Path().apply{moveTo(0f,bh*.76f);lineTo(bw*.66f,0f);lineTo(bw.toFloat(),0f);lineTo(bw.toFloat(),bh.toFloat());lineTo(0f,bh.toFloat());close()}
                canvas.drawPath(edge,brush)
                brush.color=0xff7c6253.toInt()
                val lower=Path().apply{moveTo(bw*.49f,bh.toFloat());lineTo(bw.toFloat(),bh*.38f);lineTo(bw.toFloat(),bh.toFloat());close()}
                canvas.drawPath(lower,brush)
                brush.color=0x40ffffff;brush.strokeWidth=1f
                for(i in 0..8){val y=bh*(.78f+i*.026f);canvas.drawLine(0f,y,bw*.36f,y-bh*.36f,brush)}
            }else{
            brush.shader=LinearGradient(0f,0f,bw.toFloat(),bh.toFloat(),intArrayOf(0xff25395b.toInt(),0xff746580.toInt(),0xff284f5c.toInt()),null,Shader.TileMode.CLAMP)
            canvas.drawRect(0f,0f,bw.toFloat(),bh.toFloat(),brush);brush.shader=null
            brush.color=0xff769aca.toInt();canvas.drawCircle(bw*.25f,bh*.25f,bw*.33f,brush)
            brush.color=0xffb184b8.toInt();canvas.drawCircle(bw*.75f,bh*.73f,bw*.35f,brush)
            brush.color=0x65e5f3ff;brush.strokeWidth=2f
            for(i in -4..10){val x=i*bw*.19f;canvas.drawLine(x,0f,x+bw*.65f,bh.toFloat(),brush)}
            }
            previewBitmap=bitmap;wallpaper=previewShader(bitmap)
        }
        val radius=if(settings.sliderTheme!=2 || settings.liquidBlur || settings.safeGlass)settings.blurRadiusDp else 0
        if(previewBlurRadius!=radius){
            previewBlurRadius=radius
            val raw=previewBitmap
            blurredWallpaper=if(raw==null || radius==0)wallpaper else runCatching{
                val scale=raw.width.toFloat()/phone.width().coerceAtLeast(1f)
                previewShader(previewBlur.apply(raw,if(settings.exactLandscapeMode)12f else radius*resources.displayMetrics.density*scale))
            }.getOrNull() ?: wallpaper
        }
    }
    private var previousTime=0L
    private var scenePhase=0f
    private var previewTouchX=0f
    private var previewDownLevel=.55f
    private val statusPaint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.WHITE;textSize=10f*resources.displayMetrics.scaledDensity}
    init{liquid.reset(level);contentDescription="Volume position preview. Drag to reposition."}
    fun applySettings(next:VolumeSettings,animate:Boolean,landscape:Boolean){
        val orientationChanged=landscapeDisplay!=landscape
        landscapeDisplay=landscape
        val changedPosition=orientationChanged || next.shapedBar!=settings.shapedBar || next.right!=settings.right || next.height!=settings.height || next.thinFirst!=settings.thinFirst || next.keepFull!=settings.keepFull || next.portraitLandscape!=settings.portraitLandscape || next.compactSize!=settings.compactSize || next.horizontalBar!=settings.horizontalBar || next.landscapePositionX!=settings.landscapePositionX || next.landscapeY!=settings.landscapeY
        if(orientationChanged || next.horizontalBar!=settings.horizontalBar)clearPreview()
        settings=next;materialLens.configure(settings);edgeGlow.configure(settings);landscapeGlass.configure(settings)
        val targetSide=if(next.horizontalBar)next.landscapePositionX else if(next.right)1f else 0f
        val targetY=if(next.horizontalBar)next.landscapeY else next.height
        val targetExpansion=if(next.thinFirst && !next.keepFull)0f else 1f
        if(!animate || orientationChanged){
            positionAnimator?.cancel();stopDemo();side=targetSide;vertical=targetY;expansion=targetExpansion;invalidate();return
        }
        if(changedPosition){
            stopDemo();positionAnimator?.cancel()
            val x=side;val y=vertical;val e=expansion
            positionAnimator=ValueAnimator.ofFloat(0f,1f).apply{
                duration=400;interpolator=PathInterpolator(.2f,.75f,.25f,1f)
                addUpdateListener{val t=it.animatedValue as Float;side=x+(targetSide-x)*t;vertical=y+(targetY-y)*t;expansion=e+(targetExpansion-e)*t;invalidate()};start()
            }
        }
        invalidate()
    }
    fun stopDemo(){demoAnimator?.cancel();demoAnimator=null;stretch=0f;demoReveal=1f;demoHeld=0f;level=.55f;expansion=if(settings.thinFirst && !settings.keepFull)0f else 1f;liquid.reset(level);invalidate()}
    fun playDemo(){
        positionAnimator?.cancel();stopDemo();previousTime=0L
        demoAnimator=ValueAnimator.ofFloat(0f,1f).apply{
            duration=4200L;interpolator=android.view.animation.LinearInterpolator()
            addUpdateListener{
                val t=it.animatedValue as Float
                scenePhase=t
                fun smooth(x:Float):Float{val z=x.coerceIn(0f,1f);return z*z*(3f-2f*z)}
                demoReveal=if(settings.horizontalBar)when{t<.10f->smooth(t/.10f);t<.83f->1f;t<.96f->1f-smooth((t-.83f)/.13f);else->smooth((t-.96f)/.04f)}else 1f
                expansion=if(settings.keepFull)1f else when{t<.14f->if(settings.thinFirst)smooth(t/.14f) else 1f;t<.48f->1f;t<.64f->1f-smooth((t-.48f)/.16f);t<.86f->0f;else->smooth((t-.86f)/.14f)*(if(settings.thinFirst)0f else 1f)}
                level=when{t<.18f->.55f;t<.38f->.55f+.40f*smooth((t-.18f)/.20f);t<.56f->.95f;t<.78f->.95f-.64f*smooth((t-.56f)/.22f);else->.31f+.24f*smooth((t-.78f)/.22f)}
                if(settings.beta4Glass && !landscapeDisplay){
                    demoHeld=smooth((t-.12f)/.065f)*(1f-smooth((t-.44f)/.065f))
                    level=when{
                        t<.40f->.55f+.45f*smooth((t-.16f)/.24f)
                        t<.74f->1f-smooth((t-.47f)/.27f)
                        else->.55f*smooth((t-.87f)/.13f)
                    }
                    stretch=.55f*smooth((t-.39f)/.04f)*(1f-smooth((t-.43f)/.05f))-
                        .84f*smooth((t-.73f)/.04f)*(1f-smooth((t-.80f)/.06f))
                }else{demoHeld=0f;stretch=sin(t*4f*PI.toFloat())*sin(t*PI.toFloat())}
                val now=System.nanoTime();val dt=if(previousTime==0L)1f/60f else ((now-previousTime)/1e9f).coerceIn(.004f,.06f)
                previousTime=now;liquid.advance(level,dt);invalidate()
            }
            start()
        }
    }
    private fun lerpDemo(a:Float,b:Float,t:Float)=a+(b-a)*t
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){super.onSizeChanged(w,h,oldw,oldh);clearPreview()}
    override fun onDraw(c:Canvas){
        val h=if(landscapeDisplay)minOf(height*.84f,width*.90f/2.05f)else minOf(height*.94f,width*1.9f)
        val w=if(landscapeDisplay)h*2.05f else h*.50f
        phone.set(width/2f-w/2f,height/2f-h/2f,width/2f+w/2f,height/2f+h/2f)
        val radius=minOf(w,h)*.13f
        if(w<=0f || h<=0f)return
        updatePreviewWallpaper()
        if(settings.exactLandscapeMode){
            fun move(shader:BitmapShader?,bw:Int,bh:Int){
                shader?.setLocalMatrix(Matrix().apply{
                    setScale(phone.width()*1.25f/bw,phone.height()*1.16f/bh)
                    postTranslate(phone.left-phone.width()*(.125f+.10f*sin(scenePhase*2f*PI.toFloat())),phone.top-phone.height()*.08f)
                })
            }
            previewBitmap?.let{move(wallpaper,it.width,it.height);move(blurredWallpaper,it.width,it.height)}
        }
        p.shader=wallpaper;p.alpha=255;c.drawRoundRect(phone,radius,radius,p);p.shader=null
        p.style=Paint.Style.STROKE;p.strokeWidth=resources.displayMetrics.density;p.color=0x45ffffff;c.drawRoundRect(phone,radius,radius,p);p.style=Paint.Style.FILL
        val unit=previewUnit()
        if(settings.extra(HudExtras.ISLAND)){
            islandPreview.shape(capsule,phone,unit,demoReveal)
            islandPreview.draw(c,capsule,level,demoReveal,AudioGlyph.SPEAKER,settings.extra(HudExtras.SPEAKER),if(settings.safeGlass || settings.sliderTheme!=2)null else wallpaper);return
        }
        if(settings.exactLandscapeMode){
            val slot=LandscapeGlassGeometry.slot(Rect(phone.left.toInt(),phone.top.toInt(),phone.right.toInt(),phone.bottom.toInt()),unit,side,vertical,settings.landscapeShowRouteButton,settings.landscapeShowLabel)
            val save=c.save();clip.reset();clip.addRoundRect(phone,radius,radius,Path.Direction.CW);c.clipPath(clip)
            landscapeGlass.draw(c,RectF(slot),level,level,demoReveal,stretch,stretch*3f,blurredWallpaper,wallpaper,AudioGlyph.SPEAKER,false,abs(stretch).coerceIn(0f,1f))
            c.restoreToCount(save)
            if(volumeDemo)c.drawText(landscapeGlass.opticalStatus,phone.left+6f,phone.bottom+statusPaint.textSize+3f,statusPaint)
            return
        }
        val barW=if(settings.horizontalBar)unit*(if(settings.compactSize)156f else 170f)*lerpDemo((124f+20f*level)/170f,1f,expansion)*(1f+.065f*abs(stretch))*lerpDemo(.42f,1f,demoReveal) else w*(if(settings.compactSize).025f+.118f*expansion else .027f+.132f*expansion)*(1f-.10f*abs(stretch))
        val barH=if(settings.horizontalBar)unit*(if(settings.compactSize)52f else 58f)*lerpDemo((8f-2.6f*abs(stretch))/58f,1f,expansion)*lerpDemo(.46f,1f,demoReveal) else h*((if(settings.compactSize).23f else .25f)+.04f*abs(stretch))
        val left=phone.left+w*.035f;val right=phone.right-barW-w*.035f
        val restX=left+(right-left)*side
        val slotW=204f*unit
        val horizontalRest=phone.left+(w-slotW)*side+(slotW-barW)*.5f
        val x=if(settings.horizontalBar)lerpDemo(if(side>.75f)phone.right else if(side<.25f)phone.left-barW else horizontalRest,horizontalRest,demoReveal)else restX
        val top=if(settings.horizontalBar){
            val slotH=80f*unit
            val slotTop=phone.top+(h-slotH)*vertical
            slotTop+ClassicLandscapeGeometry.edgeCenter(slotH,barH,expansion,vertical,unit)-barH/2f
        }else phone.top+h*.065f+(h*.83f-barH)*vertical
        capsule.set(x,top,x+barW,top+barH)
        if(settings.shapedBar){
            val portraitVideo=settings.beta4Glass && !landscapeDisplay
            val videoUnit=ExactIosGeometry.videoUnit(w,h,settings.portraitScale)
            val sw=if(portraitVideo)ExactIosGeometry.GLASS_SLOT_W*videoUnit
                else (if(settings.horizontalBar)ExactIosGeometry.SLOT_LONG else ExactIosGeometry.SLOT_SHORT)*unit
            val sh=if(portraitVideo)ExactIosGeometry.GLASS_SLOT_H*videoUnit
                else (if(settings.horizontalBar)ExactIosGeometry.SLOT_SHORT else ExactIosGeometry.SLOT_LONG)*unit
            val sx=if(settings.horizontalBar)phone.left+(w-sw)*side else if(settings.right)phone.right-sw else phone.left
            val sy=phone.top+(h-sh)*vertical
            ExactIosGeometry.shape(capsule,unit,sw,sh,settings.horizontalBar,settings.right,vertical,expansion,demoHeld,demoReveal,stretch,settings.beta4Glass)
            capsule.offset(sx,sy)
        }else if(settings.horizontalBar && settings.portraitLandscape){
            val slotW=230f*unit;val slotH=100f*unit
            val sx=phone.left+(w-slotW)*side;val sy=phone.top+(h-slotH)*vertical
            ClassicLandscapeGeometry.shape(capsule,unit,slotH,level,expansion,demoReveal,stretch,0f,vertical,settings.compactSize)
            capsule.offset(sx,sy)
        }
        if(settings.horizontalBar){
            if(demoReveal<=.005f)return
            val phoneClip=c.save();clip.reset();clip.addRoundRect(phone,radius,radius,Path.Direction.CW);c.clipPath(clip)
            val rad=capsule.height()/2f
            edgeGlow.halo(c,capsule,rad,true,demoReveal,expansion,level,abs(stretch).coerceIn(0f,1f))
            val optical=settings.sliderTheme==2 && materialLens.draw(c,p,capsule,rad,wallpaper,255,if(settings.shapedBar)0x71000000 else 0x301c2331,volumeOptics=true,heavy=settings.glassStrength==1,softSource=blurredWallpaper,hud=true)
            if(!optical)GlassMaterial.hudSurface(c,p,capsule,rad,if(settings.sliderTheme!=2 || settings.liquidBlur || settings.safeGlass)blurredWallpaper else wallpaper,settings,255)
            clip.reset();clip.addRoundRect(capsule,rad,rad,Path.Direction.CW)
            val save=c.save();c.clipPath(clip);p.color=GlassMaterial.hudFill(settings,255,optical);c.drawPath(liquid.makeHorizontal(capsule,level,settings.motion),p);if(expansion>.35f)liquid.horizontalParticles(c,capsule,level,settings.motion,expansion)
            val iconColor=if(level*capsule.width()>capsule.height()*.54f)VolumePalette.filledIcon(settings,255)else VolumePalette.icon(settings,Color.WHITE)
            if(expansion>.35f){val q=((expansion-.35f)/.65f).coerceIn(0f,1f);val alpha=(255*q*q*(3f-2f*q)).toInt();speaker.draw(c,if(settings.portraitLandscape)capsule.left+capsule.width()*.19f else capsule.left+capsule.height()*.54f,capsule.centerY(),capsule.height()/58f*.84f,level,(iconColor and 0x00ffffff) or (alpha shl 24))}
            c.restoreToCount(save)
            GlassMaterial.hudEdge(c,p,capsule,rad,255,resources.displayMetrics.density,settings,expansion)
            edgeGlow.rim(c,capsule,rad,true,demoReveal,expansion,level,abs(stretch).coerceIn(0f,1f))
            c.restoreToCount(phoneClip);return
        }
        if(settings.beta4Glass && portraitLens.draw(c,capsule,wallpaper,settings,level,expansion,demoReveal,demoHeld,speaker,AudioGlyph.SPEAKER))return
        val verticalRadius=capsule.width()*.5f
        edgeGlow.halo(c,capsule,verticalRadius,false,1f,expansion,level,abs(stretch).coerceIn(0f,1f))
        val optical=settings.sliderTheme==2 && materialLens.draw(c,p,capsule,verticalRadius,wallpaper,255,if(settings.shapedBar)0x71000000 else 0x301c2331,volumeOptics=true,heavy=settings.glassStrength==1,softSource=blurredWallpaper,hud=true)
        if(!optical)GlassMaterial.hudSurface(c,p,capsule,verticalRadius,if(settings.sliderTheme!=2 || settings.liquidBlur || settings.safeGlass)blurredWallpaper else wallpaper,settings,255)
        clip.reset();clip.addRoundRect(capsule,verticalRadius,verticalRadius,Path.Direction.CW)
        val save=c.save();c.clipPath(clip);p.color=GlassMaterial.hudFill(settings,255,optical);c.drawPath(liquid.make(capsule,level,settings.motion),p)
        liquid.particles(c,capsule,level,settings.motion,1f);c.restoreToCount(save)
        GlassMaterial.hudEdge(c,p,capsule,verticalRadius,255,resources.displayMetrics.density,settings,expansion)
        edgeGlow.rim(c,capsule,verticalRadius,false,1f,expansion,level,abs(stretch).coerceIn(0f,1f))
        if(expansion>.35f){
            val color=VolumePalette.filledIcon(settings,255)
            speaker.draw(c,capsule.centerX(),capsule.bottom-capsule.height()*(if(settings.shapedBar).16f else .19f),if(settings.shapedBar)capsule.width()*.0155f else barW/58f*.90f,level,color)
        }
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(!interactive)return false
        if(settings.exactLandscapeMode && volumeDemo){
            when(e.actionMasked){
                MotionEvent.ACTION_DOWN->{parent.requestDisallowInterceptTouchEvent(true);demoAnimator?.cancel();previewTouchX=e.x;previewDownLevel=level;demoReveal=1f;return true}
                MotionEvent.ACTION_MOVE->{val next=(previewDownLevel+(e.x-previewTouchX)/(phone.width()*.45f).coerceAtLeast(1f)).coerceIn(0f,1f);stretch=((next-level)*16f).coerceIn(-1f,1f);level=next;scenePhase=(scenePhase+.012f)%1f;invalidate();return true}
                MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{parent.requestDisallowInterceptTouchEvent(false);stretch=0f;invalidate();performClick();return true}
            }
            return true
        }
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_MOVE->{
                parent.requestDisallowInterceptTouchEvent(true)
                val h=phone.height()
                if(h>0){
                    if(settings.horizontalBar){
                        val unit=previewUnit()
                        val specialSlot=if(settings.exactLandscapeMode)LandscapeGlassGeometry.slot(Rect(0,0,phone.width().toInt(),phone.height().toInt()),unit,routeVisible=settings.landscapeShowRouteButton,labelVisible=settings.landscapeShowLabel)else null
                        val bw=specialSlot?.width()?.toFloat() ?: (if(settings.shapedBar)ExactIosGeometry.SLOT_LONG else if(settings.portraitLandscape)230f else 204f)*unit
                        val bh=specialSlot?.height()?.toFloat() ?: (if(settings.shapedBar)ExactIosGeometry.SLOT_SHORT else if(settings.portraitLandscape)100f else 80f)*unit
                        val margin=0f
                        val x=((e.x-phone.left-margin-bw/2f)/(phone.width()-2*margin-bw).coerceAtLeast(1f)).coerceIn(0f,1f)
                        val y=((e.y-phone.top-bh/2f)/(h-bh).coerceAtLeast(1f)).coerceIn(0f,1f)
                        changed(settings.copy(landscapeX=x,landscapeY=y))
                    }else if(settings.beta4Glass && !landscapeDisplay){
                        val slotHeight=ExactIosGeometry.GLASS_SLOT_H*ExactIosGeometry.videoUnit(phone.width(),h,settings.portraitScale)
                        val y=((e.y-phone.top-slotHeight*.5f)/(h-slotHeight).coerceAtLeast(1f)).coerceIn(0f,1f)
                        changed(settings.copy(right=e.x>phone.centerX(),height=y))
                    }else changed(settings.copy(right=e.x>phone.centerX(),height=((e.y-phone.top-h*.065f-h*.125f)/(h*.58f)).coerceIn(0f,1f)))
                }
                return true
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{parent.requestDisallowInterceptTouchEvent(false);performClick();return true}
        }
        return true
    }
    override fun performClick():Boolean{super.performClick();return true}
    override fun onDetachedFromWindow(){positionAnimator?.cancel();demoAnimator?.cancel();super.onDetachedFromWindow()}
}

/** Drawable samples the in-app scene, not other apps' private screen contents. */
private class SettingsGlassDrawable(private val owner:View,private val radiusDp:Float,
    private val theme:()->Int,private val source:()->Shader?):android.graphics.drawable.Drawable(){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val r=RectF()
    private val density=owner.resources.displayMetrics.density
    private val lens=LiquidMaterial(density)
    override fun draw(canvas:Canvas){
        r.set(bounds)
        val rad=(radiusDp*density).coerceAtMost(min(r.width(),r.height())*.5f)
        val mode=theme()
        if(mode!=2 || !lens.draw(canvas,p,r,rad,source(),245,0x65151b26)){
            p.style=Paint.Style.FILL;p.shader=null
            p.color=Color.argb(if(mode==0)30 else 20,190,205,225)
            canvas.drawRoundRect(r,rad,rad,p)
        }
        p.style=Paint.Style.STROKE;p.strokeWidth=.75f*density;p.color=0x284f637f;canvas.drawRoundRect(r,rad,rad,p);p.style=Paint.Style.FILL
    }
    override fun setAlpha(alpha:Int){}
    override fun setColorFilter(filter:ColorFilter?){}
    @Deprecated("Deprecated in Android") override fun getOpacity()=PixelFormat.TRANSLUCENT
}
