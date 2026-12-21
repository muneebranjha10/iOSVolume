package com.s23hype.iosvolume

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import com.drdisagree.glasslayer.xposed.glass.LiquidGlassShader
import com.drdisagree.glasslayer.xposed.glass.LiquidGlassStyle
import kotlin.math.*

internal class CapsuleView(context: Context, initial: Float, private val adjust: (Float) -> Unit, private val failure: () -> Unit, private val frameReady: () -> Unit) : View(context) {
    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val percentPaint=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        textAlign=Paint.Align.CENTER;typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
    }
    private var percentValue=-1
    private var percentLabel=""
    private var lastStepHaptic=0L
    fun volumeStepHaptic(){
        val now=SystemClock.uptimeMillis()
        if(palette.stepHaptics && now-lastStepHaptic>=45L){
            lastStepHaptic=now
            performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
        }
    }
    private fun drawPercentage(c:Canvas,fill:Path,x:Float,y:Float,alpha:Int){
        if(!palette.showPercent || alpha<5)return
        val value=(target.coerceIn(0f,1f)*100f).roundToInt()
        if(value!=percentValue){percentValue=value;percentLabel="$value%"}
        percentPaint.textSize=dp(11f)
        val baseline=y-(percentPaint.ascent()+percentPaint.descent())*.5f
        val empty=c.save()
        c.clipOutPath(fill);percentPaint.color=VolumePalette.icon(palette,Color.argb(alpha,242,242,245))
        c.drawText(percentLabel,x,baseline,percentPaint);c.restoreToCount(empty)
        val full=c.save()
        c.clipPath(fill);percentPaint.color=VolumePalette.filledIcon(palette,alpha)
        c.drawText(percentLabel,x,baseline,percentPaint);c.restoreToCount(full)
    }
    private val shape = RectF()
    private val clip = Path()
    private val thinFill=Path()
    private val fillBounds=RectF()
    private val liquid = LiquidFill()
    private var motionStyle=1
    private var materialTheme=2
    private var heavyGlass=false
    private var liquidBlur=false
    private val liquidMaterial=LiquidMaterial(d)
    private val portraitLens=PortraitGlassLens()
    private val edgeGlow=EdgeGlow(d)
    private var waveMoving=false
    private val edgePath = Path()
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var edgePulse = 0f
    private var edgePulseTarget = 0f
    private var edgeVelocity = 0f
    private var edgeUntil = 0L
    private val speaker = SpeakerGlyph()
    private val landscapeGlass=LandscapeGlassRenderer(d)
    private val island=IslandVolume()
    private val islandSlot=RectF()
    private val doubleTap=VolumeDoubleTap()
    private var tapDownAt=0L
    var onDoubleTapMute:(()->Unit)?=null
    private var bluetoothUntil=0L
    private val bluetoothPaint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val bluetoothGlyph=SpeakerGlyph()
    private fun finishTap(e:MotionEvent){
        if(!palette.extra(HudExtras.DOUBLE_TAP) || onDoubleTapMute==null || e.eventTime-tapDownAt !in 0L..250L){doubleTap.reset();return}
        if(doubleTap.tap(e.eventTime,e.x,e.y,dp(22f)))onDoubleTapMute?.invoke()
    }
    private fun drawBluetoothPulse(c:Canvas){
        val remaining=bluetoothUntil-SystemClock.uptimeMillis()
        if(!palette.extra(HudExtras.BLUETOOTH) || remaining<=0L || shape.isEmpty)return
        val reveal=min(1f,min((1200L-remaining).coerceAtLeast(0L)/180f,remaining/250f))
        val rr=min(shape.width(),shape.height())*.26f
        val x=if(horizontalBar)shape.right-rr*1.28f else shape.centerX()
        val y=if(horizontalBar)shape.centerY() else shape.top+rr*1.28f
        bluetoothPaint.color=Color.argb((reveal*210).toInt(),26,33,45)
        c.drawCircle(x,y,rr*(.84f+.16f*reveal),bluetoothPaint)
        bluetoothGlyph.draw(c,x,y,rr/15f,1f,Color.argb((reveal*255).toInt(),220,239,255),AudioGlyph.BLUETOOTH)
        postInvalidateOnAnimation()
    }
    var onRouteClick:(()->Unit)?=null
    private var routePressed=false
    private var routePointer=-1
    private var landscapePointer=-1
    private var audioGlyph=AudioGlyph.SPEAKER
    fun setAudioGlyph(icon:AudioGlyph,call:Boolean){
        if(audioGlyph!=icon){
            if(palette.extra(HudExtras.BLUETOOTH) && icon==AudioGlyph.BLUETOOTH)bluetoothUntil=SystemClock.uptimeMillis()+1200L else bluetoothUntil=0L
            audioGlyph=icon;invalidate()
        }
        val label=when(icon){AudioGlyph.BELL->"Ringtone volume";AudioGlyph.ALARM->"Alarm volume";AudioGlyph.NOTIFICATION->"Notification volume";AudioGlyph.SYSTEM->"System volume";AudioGlyph.REMOTE->"Remote playback volume";else->if(call)"Call volume" else "Media volume"}
        if(contentDescription!=label)contentDescription=label
    }
    private val loc = IntArray(2)
    private val matrix = Matrix()
    private var backgroundShader: BitmapShader? = null
    private var rawShader:BitmapShader?=null
    private var crop = Rect()
    private var scale = 1f
    private var scaleY = 1f
    private var blurScaleX=1f
    private var blurScaleY=1f
    private var frame: Bitmap? = null
    private val lastShape = RectF()
    private var backdropDirty = true
    private var previewBackdrop=false
    private var readyPosted = false
    private var rightSide = false
    private var cyan = false
    private var palette=VolumeSettings()
    private var compactMode = false
    private var horizontalBar = false
    private var horizontalAnchor=0f
    private var horizontalVerticalAnchor=0f
    private var presses = 1
    private var handedOff = false
    var onExpandedByTouch: (() -> Unit)? = null
    var onAdjustmentFinished: (() -> Unit)? = null
    fun isCompact():Boolean=compactMode
    fun touchInProgress():Boolean=dragging || longFired || routePressed
    fun displayedLevel():Float=level.coerceIn(0f,1f)
    fun pulseAtLimit(){
        if(dragging || showTarget==0f)return
        if(target>=.995f || target<=.005f){
            stretchTarget=if(target>=.995f)1f else -1f
            stretchUntil=SystemClock.uptimeMillis()+180L;start()
        }
    }
    fun shrinkForKey(){
        // Full first gets its entire visible interval even on a held key.
        if(palette.beta4Glass && SystemClock.uptimeMillis()<compactAt)return
        shrinkToEdge()
    }
    fun shrinkToEdge() {
        if(palette.keepFull || showTarget==0f || compactMode)return
        compactMode=true;presses=2;expandTarget=0f;titleVisible=false
        stretchTarget=0f;stretchUntil=0L;holdTarget=0f
        start()
    }
    var onLongPress: (() -> Unit)? = null
    private var downX=0f
    private var longFired=false
    private var compactTouch=false
    private var temporaryExpansion=false
    private var exactHeld=0f
    private var exactHeldVelocity=0f
    private var titleVisible=false
    private val titlePaint=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        textAlign=Paint.Align.CENTER;typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);textSize=dp(11f)
    }
    private val volumeTitle=UiText.tr(context,"Volume")
    private val expandThin=Runnable{
        if(palette.holdExpand && !palette.keepFull && dragging && compactTouch && !hasDragged && isShown){
            temporaryExpansion=true;compactMode=false;expandTarget=1f;titleVisible=true
            if(palette.stepHaptics)performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
            start()
        }
    }
    private fun drawVolumeTitle(c:Canvas,expansion:Float,vis:Float){
        if(!palette.volumeTitle || expansion<.50f)return
        val beta4=palette.beta4Glass
        if(!beta4 && !titleVisible)return
        val reveal=if(beta4)exactHeld.coerceIn(0f,1f) else 1f
        val alpha=(vis*reveal*((expansion-.50f)/.50f).coerceIn(0f,1f)*255f).toInt()
        if(alpha<1)return
        val unit=if(beta4)ExactIosGeometry.portraitUnit(width.toFloat(),height.toFloat()) else d
        titlePaint.textSize=unit*(if(beta4)11.8f else if(palette.shapedBar)12f else 11f)
        if(beta4){
            val room=(width-2f*unit).coerceAtLeast(1f)
            val measured=titlePaint.measureText(volumeTitle)
            if(measured>room)titlePaint.textSize*=room/measured
        }
        val half=(titlePaint.measureText(volumeTitle)*.5f+unit).coerceAtMost(width*.5f)
        val x=shape.centerX().coerceIn(half,width-half)
        val h=unit*(if(beta4)15f else if(palette.shapedBar)17f else 18f)
        val gap=unit*(if(beta4)5f else if(palette.shapedBar)5f else 4f)
        val y=when{
            shape.top>=h+gap->shape.top-h-gap
            shape.bottom+gap+h<=height->shape.bottom+gap
            else->return // do not draw a label on top of a slider when space is constrained
        }
        // Floating text only. No rectangle, pill or background surface.
        titlePaint.color=Color.argb(alpha,248,248,248)
        c.drawText(volumeTitle,x,y+h*.5f-(titlePaint.ascent()+titlePaint.descent())*.5f,titlePaint)
    }
    fun hardwarePress(){
        if((palette.pressDepth || palette.extra(HudExtras.EDGE)) && showTarget>0f)pulseEdge()
    }
    private fun pressAmount(vis:Float):Float=if((palette.pressDepth || palette.extra(HudExtras.EDGE)) && palette.motionFactor(palette.pressAmount)>0f)edgePulse.coerceIn(0f,1f)*vis else 0f
    private fun displaceForPress(vis:Float){
        val amount=pressAmount(vis)
        if(amount<.001f)return
        val push=dp(3.5f)*amount*palette.motionFactor(palette.pressAmount)
        if(horizontalBar){
            val dy=if(horizontalVerticalAnchor>.75f)-push else push
            shape.offset(0f,dy)
        }else shape.offset(if(rightSide)-push else push,0f)
    }
    private fun drawPressDepth(c:Canvas,vis:Float){
        val amount=pressAmount(vis)
        if(amount<.015f)return
        // Independent curved black edge, outside the glass clip.
        // Use the existing HUD window; never create a second overlay.
        val horizontal=horizontalBar
        // A centered horizontal capsule has no adjacent physical edge.
        if(horizontal && horizontalVerticalAnchor in .02f.. .98f)return
        val mirrored=if(horizontal)horizontalVerticalAnchor>.5f else rightSide
        val extent=if(horizontal)width.toFloat() else height.toFloat()
        val cross=if(horizontal)height.toFloat() else width.toFloat()
        val center=if(horizontal)shape.centerX() else shape.centerY()
        val half=min(dp(67f),if(horizontal)shape.width()*.46f else shape.height()*.46f)
        val from=(center-half).coerceIn(0f,extent)
        val to=(center+half).coerceIn(0f,extent)
        val middle=(from+to)*.5f
        val span=(to-from)*.5f
        val edge=if(mirrored)cross else 0f
        val tip=edge+(if(mirrored)-1f else 1f)*dp(6.5f)*amount*palette.motionFactor(palette.pressAmount)
        edgePath.reset()
        if(horizontal){
            edgePath.moveTo(from,edge)
            edgePath.cubicTo(from+span*.40f,edge,middle-span*.52f,tip,middle,tip)
            edgePath.cubicTo(middle+span*.52f,tip,to-span*.40f,edge,to,edge)
        }else{
            edgePath.moveTo(edge,from)
            edgePath.cubicTo(edge,from+span*.40f,tip,middle-span*.52f,tip,middle)
            edgePath.cubicTo(tip,middle+span*.52f,edge,to-span*.40f,edge,to)
        }
        edgePath.close()
        edgePaint.color=Color.argb((amount*235f).toInt(),0,0,0)
        c.drawPath(edgePath,edgePaint)
    }
    private fun finishTemporaryExpansion(){
        if(temporaryExpansion && !palette.keepFull){
            compactMode=true;presses=2;expandTarget=0f
            // Keep the label alive until the spring shrinks below its fade threshold.
            start()
        }
        temporaryExpansion=false
    }
    private var holdSqueeze=0f
    private var holdTarget=0f
    private var holdVelocity=0f
    private val openAfterHaptic=Runnable {
        holdTarget=0f
        if(isShown && showTarget>0f){start();onLongPress?.invoke()}
        if(!longFired)onAdjustmentFinished?.invoke()
    }
    private val longPress=Runnable {
        if(dragging && !hasDragged && isShown && onLongPress!=null) {
            longFired=true; dragging=false; stretchTarget=0f; stretchUntil=0L
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            holdTarget=1f
            start()
            postDelayed(openAfterHaptic,120L)
        }
    }
    fun cancelGesture() {
        routePressed=false;routePointer=-1;landscapePointer=-1;doubleTap.reset()
        removeCallbacks(longPress); removeCallbacks(openAfterHaptic); removeCallbacks(compact);removeCallbacks(expandThin)
        finishTemporaryExpansion();compactTouch=false;titleVisible=false
        dragging=false;longFired=false;holdTarget=0f;stretchTarget=0f;stretchUntil=0L
    }
    private var shown = 0f
    private var showTarget = 1f
    private var expanded = 0f
    private var expandTarget = 1f
    private var level = initial
    private var target = initial
    private var velocity = 0f
    private var shapeVelocity = 0f
    private var showVelocity = 0f
    private var dragging = false
    private var last = 0L
    private var ticking = false
    private var broken = false
    // Independent spring for real capsule deformation.
    private var stretch = 0f
    private var stretchVelocity = 0f
    private var stretchTarget = 0f
    private var stretchUntil = 0L
    private var compactAt = 0L
    private var downY = 0f
    private var downLevel = 0f
    private var lastDragFraction=0f
    private var hasDragged = false
    init {
        isClickable = true; contentDescription = "Media volume"; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        // API 35+ per-view refresh request, optional on vendor builds.
        runCatching { View::class.java.getMethod("setRequestedFrameRate",Float::class.javaPrimitiveType).invoke(this,120f) }
    }
    private fun dp(v: Float) = v * d
    private fun lerp(a: Float,b: Float,t: Float) = a + (b-a)*t
    fun setBackdrop(bitmap: Bitmap?, rect: Rect, sampleScale: Float, sampleScaleY: Float,raw:Bitmap?=null) {
        frame = bitmap; crop = Rect(rect); scale = sampleScale; scaleY = sampleScaleY
        blurScaleX=bitmap?.let{it.width.toFloat()/rect.width().coerceAtLeast(1)} ?: sampleScale
        blurScaleY=bitmap?.let{it.height.toFloat()/rect.height().coerceAtLeast(1)} ?: sampleScaleY
        backgroundShader = bitmap?.let{BitmapShader(it, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setFilterMode(BitmapShader.FILTER_MODE_LINEAR) }}
        rawShader=raw?.let{BitmapShader(it,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP).apply{setFilterMode(BitmapShader.FILTER_MODE_LINEAR)}}
        backdropDirty = true
        invalidate()
    }
    // Only used by the in-app sandbox. Coordinates are local to this view,
    // and the source is a generated bitmap, never a screen capture.
    fun setPreviewBackdrop(blurred:Bitmap,rect:Rect,raw:Bitmap){
        previewBackdrop=true
        setBackdrop(blurred,rect,raw.width.toFloat()/rect.width().coerceAtLeast(1),raw.height.toFloat()/rect.height().coerceAtLeast(1),raw)
    }
    private fun backdropLocation(){if(previewBackdrop){loc[0]=0;loc[1]=0}else getLocationOnScreen(loc)}
    fun setStyle(settings: VolumeSettings) {
        if(palette.extra(HudExtras.DOUBLE_TAP)!=settings.extra(HudExtras.DOUBLE_TAP))doubleTap.reset()
        if(horizontalBar!=settings.horizontalBar){
            horizontalBar=settings.horizontalBar;cancelGesture();compactMode=false;expandTarget=1f;expanded=1f;shapeVelocity=0f;start()
        }
        if(settings.keepFull && !settings.beta4Glass){temporaryExpansion=false}
        if(settings.keepFull && compactMode){compactMode=false;expandTarget=1f;removeCallbacks(compact);removeCallbacks(expandThin);start()}
        if(palette.holdExpand && !settings.holdExpand && compactTouch && dragging){
            removeCallbacks(expandThin);temporaryExpansion=false;compactMode=false;expandTarget=1f;titleVisible=true;start()
        }
        horizontalAnchor=settings.landscapePositionX;horizontalVerticalAnchor=settings.landscapeY
        liquid.waveScale=settings.motionFactor(settings.waveAmount)
        landscapeGlass.configure(settings)
        palette=settings;rightSide = settings.right; cyan = settings.cyan; motionStyle=settings.motion; materialTheme=settings.sliderTheme;heavyGlass=settings.glassStrength==1;liquidBlur=settings.liquidBlur && settings.blurRadiusDp>0;liquidMaterial.configure(settings);edgeGlow.configure(settings);backdropDirty=true;invalidate()
    }
    fun clearBackdrop() { portraitLens.clear(); frame = null; backgroundShader = null; rawShader=null; backdropDirty = true; invalidate() }
    fun markHandedOff() {
        handedOff=true
        if(palette.beta4Glass && !palette.keepFull && !compactMode && !dragging)scheduleCompact(850L)
    }
    fun open(startCompact: Boolean = false) {
        cancelGesture()
        titleVisible=false;compactTouch=false;temporaryExpansion=false;removeCallbacks(expandThin)
        velocity=0f;edgePulse=0f;edgeVelocity=0f;edgePulseTarget=0f;edgeUntil=0L;exactHeld=0f;exactHeldVelocity=0f
        val useCompact=startCompact && !palette.keepFull
        shown = .04f; expanded = if (useCompact) 0f else 1f; showTarget = 1f
        holdSqueeze=0f;holdTarget=0f;holdVelocity=0f
        shapeVelocity=0f; showVelocity=0f; removeCallbacks(compact)
        liquid.reset(level);waveMoving=false
        
        compactMode = useCompact; presses = if (useCompact) 2 else 1
        expandTarget = if (useCompact) 0f else 1f
        if(palette.beta4Glass && !palette.keepFull && !useCompact && (handedOff || previewBackdrop))scheduleCompact(850L)
        stretch = 0f; stretchVelocity = 0f; stretchTarget = 0f; stretchUntil = 0L
        pulseEdge()
        start()
    }
    // Settings-only sandbox calls this; no audio or SystemUI action.
    fun previewExpansion(full:Boolean){
        if(showTarget==0f)reopen()
        if(!full && palette.keepFull)return
        compactMode=!full;expandTarget=if(full)1f else 0f
        if(palette.shapedBar)temporaryExpansion=full
        titleVisible=full;start()
    }
    fun currentShape():RectF = RectF(shape)
    fun restingShape(value:Float, windowWidth:Int, windowHeight:Int=height):RectF {
        if(palette.extra(HudExtras.ISLAND))return RectF().also{island.shape(it,RectF(0f,0f,windowWidth.toFloat(),windowHeight.toFloat()),d,1f)}
        if(palette.exactLandscapeMode)return LandscapeGlassGeometry.layout(RectF(0f,0f,windowWidth.toFloat(),windowHeight.toFloat()),1f,palette.landscapeShowRouteButton,palette.landscapeShowLabel,value,anchorX=horizontalAnchor,anchorY=horizontalVerticalAnchor,compact=palette.compactSize).track
        if(palette.shapedBar)return RectF().also{ExactIosGeometry.shape(it,d,windowWidth.toFloat(),windowHeight.toFloat(),horizontalBar,rightSide,horizontalVerticalAnchor,1f,0f,1f,0f,palette.beta4Glass)}
        if(horizontalBar && palette.portraitLandscape)return RectF().also{ClassicLandscapeGeometry.shape(it,d,dp(100f),value,1f,1f,0f,0f,horizontalVerticalAnchor,palette.compactSize)}
        if(horizontalBar){val w=dp(if(palette.compactSize)156f else 170f);val h=dp(if(palette.compactSize)52f else 58f);val cx=windowWidth/2f;val cy=ClassicLandscapeGeometry.edgeCenter(dp(80f),h,1f,horizontalVerticalAnchor,d);return RectF(cx-w/2f,cy-h/2f,cx+w/2f,cy+h/2f)}
        val w=dp(if(palette.compactSize)52f else 58f)
        val inset=dp(if(palette.compactSize)39f else 43f)
        val cx=if(rightSide) windowWidth-inset else inset
        val bottom=dp(if(palette.compactSize)194f else 198f)
        val v=value.coerceIn(0f,1f)
        return RectF(cx-w*.5f,bottom-dp(if(palette.compactSize)154f+6f*v else 166f+7f*v),cx+w*.5f,bottom)
    }
    fun resumeFromMixer(value:Float) {
        cancelGesture()
        shown=1f;showTarget=1f;expanded=1f;expandTarget=1f;compactMode=false;presses=1
        level=value.coerceIn(0f,1f);target=level
        velocity=0f;shapeVelocity=0f;showVelocity=0f;stretch=0f;stretchVelocity=0f
        holdSqueeze=0f;holdVelocity=0f;holdTarget=0f;exactHeld=0f;exactHeldVelocity=0f
        edgePulse=0f;edgeVelocity=0f;edgePulseTarget=0f;edgeUntil=0L
        liquid.reset(level);backdropDirty=true;invalidate()
    }
    private fun pulseEdge() {
        edgePulseTarget = 1f
        edgeUntil = SystemClock.uptimeMillis()+95L
        start()
    }
    fun reopenForKey(thinFirst:Boolean){
        removeCallbacks(compact)
        compactMode=thinFirst && !palette.keepFull
        expanded=if(compactMode)0f else 1f
        shapeVelocity=0f;exactHeld=0f;exactHeldVelocity=0f
        presses=if(compactMode)2 else 1
        if(palette.beta4Glass && !palette.keepFull && !compactMode)scheduleCompact(850L)
        reopen()
    }
    fun reopen(){
        showTarget=1f
        expandTarget=if(compactMode)0f else 1f
        start()
    }
    fun collapse() {
        cancelGesture()
        // Normal dismiss slides away without entering edge mode.
        showTarget = 0f
        stretchTarget = 0f; stretchUntil = 0L; edgePulseTarget = 0f; edgeUntil = 0L; start()
    }
    fun dispose() { cancelGesture(); ticking = false; removeCallbacks(step); removeCallbacks(compact); clearBackdrop() }
    fun exitSettled():Boolean=broken || (showTarget==0f && shown<=.003f && abs(showVelocity)<.02f)
    override fun onDetachedFromWindow(){dispose();super.onDetachedFromWindow()}
    fun syncActualVolume(v:Float){
        val actual=v.coerceIn(0f,1f)
        if(dragging){
            target=actual
            start();invalidate()
        }else setVolume(actual)
    }
    fun setVolume(v: Float) {
        if (dragging || showTarget==0f || abs(v-target) < .001f) return
        val next = v.coerceIn(0f,1f)
        val delta = next - target
        target = next; showTarget = 1f
        
        expandTarget = if (compactMode) 0f else 1f
        // Avoid deforming the entire lens for each ordinary audio step.
        val amount = if (palette.beta4Glass && next in .001f.. .999f) 0f else if ((next >= .999f && delta > 0f) || (next <= .001f && delta < 0f)) .96f else (.43f + abs(delta)*1.5f).coerceAtMost(.80f)
        stretchTarget = if (delta > 0f) amount else -amount
        stretchUntil = SystemClock.uptimeMillis() + 145L
        start()
    }
    fun setPressCount(count: Int, direction: Int = 0) {
        if (dragging || showTarget == 0f) return
        presses = count.coerceAtLeast(1)
        val enteringCompact=count>=2 && !compactMode && !palette.keepFull
        if (count >= 2 && !palette.keepFull) compactMode = true
        expandTarget = if (compactMode) 0f else 1f
        if(enteringCompact) {
            titleVisible=false
            // Morph from the current spring position rather than reinitializing the view.
            stretchTarget=0f;stretchUntil=0L;edgePulseTarget=0f;edgeUntil=0L
        }
        
        if (!compactMode && direction != 0) pulseEdge()
        if (direction != 0) {
            stretchTarget = direction.coerceIn(-1,1)*.86f
            stretchUntil = SystemClock.uptimeMillis()+145L
        }
        start()
    }
    fun isAdjusting(): Boolean = dragging || abs(target-level) > .003f || abs(velocity) > .03f || abs(stretch-stretchTarget) > .025f
    private val compact = Runnable { if (!palette.keepFull && !dragging && showTarget > 0f) { compactMode=true; expandTarget = 0f; titleVisible=false;start() } }
    private fun scheduleCompact(delay: Long) { compactAt = SystemClock.uptimeMillis()+delay; removeCallbacks(compact); postDelayed(compact, delay) }
    private fun start() { if (!broken && !ticking) { ticking = true; last = 0L; postOnAnimation(step) } }
    private val step = object : Runnable {
        override fun run() {
            if (!ticking || broken){ticking=false;return}
            val now = System.nanoTime()
            val elapsed = if (last == 0L) 1f/120f else ((now-last)/1e9f).coerceIn(.001f,.10f)
            last = now
            if (SystemClock.uptimeMillis() >= stretchUntil) stretchTarget = 0f
            if (SystemClock.uptimeMillis() >= edgeUntil) edgePulseTarget = 0f
            val steps = ceil(elapsed * 120f).toInt().coerceIn(1,12)
            val dt = elapsed / steps
            val fillRate=palette.motionFactor(palette.fillSpeed)
            val shapeRate=palette.motionFactor(if(compactMode)palette.shrinkSpeed else palette.expandSpeed)
            val revealRate=palette.motionFactor(if(showTarget==0f)palette.closeSpeed else palette.openSpeed)
            val stretchRate=palette.motionFactor(palette.stretchSpeed)
            val damp=palette.motionFactor(palette.springDamping)
            val beta4=palette.beta4Glass
            val wideTouch=beta4 && dragging && !compactTouch
            val heldTarget=if(palette.shapedBar && (temporaryExpansion || wideTouch))1f else 0f
            val heldK=if(beta4)545f else 440f
            val heldD=if(beta4)36f else 37f
            val tracking=beta4 && dragging && hasDragged
            val stretchK=if(beta4)610f else if(palette.fluidMotion)270f else 330f
            val stretchD=if(beta4)37f else if(palette.fluidMotion)22f else 26f
            repeat(steps) {
                val fillK=if(tracking)1850f else if(palette.extra(HudExtras.MUTE_MOTION) && target<=.001f)240f else if(palette.shapedBar)460f else if(palette.fluidMotion)300f else 410f
                val fillD=if(tracking)79f else if(palette.extra(HudExtras.MUTE_MOTION) && target<=.001f)30f else if(palette.shapedBar)40f else if(palette.fluidMotion)29f else 35f
                velocity += ((target-level)*fillK*fillRate*fillRate - velocity*fillD*fillRate*damp)*dt; level += velocity*dt
                if(level<0f || level>1f){level=level.coerceIn(0f,1f);velocity=0f}
                val stiffness=if(palette.shapedBar){if(compactMode)560f else 440f}else if(palette.fluidMotion){if(compactMode)470f else 390f}else if(compactMode)530f else 405f
                val damping=if(palette.shapedBar){if(compactMode)42f else 37f}else if(palette.fluidMotion){if(compactMode)40f else 35f}else if(compactMode)39f else 34f
                shapeVelocity += ((expandTarget-expanded)*stiffness*shapeRate*shapeRate - shapeVelocity*damping*shapeRate*damp)*dt; expanded += shapeVelocity*dt
                val revealK=if(palette.shapedBar){if(showTarget==0f)520f else 430f}else if(showTarget==0f){if(horizontalBar && !palette.portraitLandscape && !compactMode)760f else 470f}else if(horizontalBar && !palette.portraitLandscape && !compactMode)490f else 365f
                val revealD=if(palette.shapedBar){if(showTarget==0f)43f else 36f}else if(showTarget==0f){if(horizontalBar && !palette.portraitLandscape && !compactMode)49f else 39f}else if(horizontalBar && !palette.portraitLandscape && !compactMode)37f else 32f
                showVelocity += ((showTarget-shown)*revealK*revealRate*revealRate - showVelocity*revealD*revealRate*damp)*dt; shown += showVelocity*dt
                stretchVelocity += ((stretchTarget-stretch)*stretchK*stretchRate*stretchRate - stretchVelocity*stretchD*stretchRate*damp)*dt
                stretch += stretchVelocity*dt
                edgeVelocity += ((edgePulseTarget-edgePulse)*820f-edgeVelocity*39f)*dt
                edgePulse += edgeVelocity*dt
                holdVelocity+=((holdTarget-holdSqueeze)*850f-holdVelocity*38f)*dt
                holdSqueeze+=holdVelocity*dt
                exactHeldVelocity+=((heldTarget-exactHeld)*heldK-exactHeldVelocity*heldD)*dt
                exactHeld+=exactHeldVelocity*dt
            }
            if(compactMode && expanded<.50f && expandTarget==0f)titleVisible=false
            waveMoving=if(motionStyle==0 || (liquid.waveScale<=0f && motionStyle!=2)){liquid.reset(level);false}else liquid.advance(level,elapsed)
            invalidate()
            if (!waveMoving && abs(exactHeld-heldTarget)<.002f && abs(exactHeldVelocity)<.01f && abs(holdSqueeze-holdTarget)<.002f && abs(holdVelocity)<.01f && abs(shown-showTarget)<.002f && abs(showVelocity)<.01f && abs(expanded-expandTarget)<.002f && abs(shapeVelocity)<.01f && abs(level-target)<.002f && abs(velocity)<.01f && abs(stretch-stretchTarget)<.002f && abs(stretchVelocity)<.01f && (dragging || stretchTarget==0f) && edgePulseTarget==0f && abs(edgePulse)<.003f && abs(edgeVelocity)<.02f) { exactHeld=heldTarget;exactHeldVelocity=0f;shown=showTarget; expanded=expandTarget; level=target; stretch=stretchTarget; edgePulse=0f; edgeVelocity=0f; ticking=false; invalidate() }
            if (ticking) postOnAnimation(this)
        }
    }
    private val cadence=RenderCadence("Capsule")
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (broken || (showTarget==0f && shown<=.003f)) return
        val drawStarted=System.nanoTime()
        try { drawCapsule(canvas); drawBluetoothPulse(canvas); cadence.record(drawStarted); if (!handedOff && !readyPosted && shown >= .32f && (if(palette.defaultPortrait)width>0 && height>0 else if(palette.exactLandscapeMode)width >= dp(110f) && height >= dp(32f) else if(horizontalBar)width >= dp(180f) && height >= dp(72f) else width >= dp(65f) && height >= dp(190f))) { readyPosted = true; post { frameReady(); readyPosted = false } } } catch (e: Throwable) { broken = true; android.util.Log.e("iOSVolume", "Glass shader failed", e); post { failure() } }
    }
    private fun drawHudMaterial(c:Canvas,radius:Float,opacity:Int):Boolean{
        val clear=materialTheme==2 && !liquidBlur && !palette.safeGlass
        // Clear mode never substitutes the blurred texture for its sharp source.
        val sharp=if(clear)rawShader else rawShader ?: backgroundShader
        val soft=backgroundShader
        val optical=materialTheme==2 && liquidMaterial.draw(c,p,shape,radius,sharp,opacity,if(palette.shapedBar)0x71000000 else 0x301c2331,volumeOptics=true,heavy=heavyGlass,softSource=soft,hud=true)
        if(!optical)GlassMaterial.hudSurface(c,p,shape,radius,
            if(clear)sharp else soft ?: sharp,palette,opacity)
        return optical
    }
    private fun drawCapsule(c: Canvas) {
        // The material renderer already handles unsupported/software canvases.
        if(palette.exactLandscapeMode){drawLandscapeGlass(c);if(palette.extra(HudExtras.EDGE))drawPressDepth(c,shown.coerceIn(0f,1f));return}
        if(palette.extra(HudExtras.ISLAND) && horizontalBar){
            islandSlot.set(0f,0f,width.toFloat(),height.toFloat())
            island.shape(shape,islandSlot,d,shown)
            syncGlassBackdrop()
            island.draw(c,shape,level,shown,audioGlyph,palette.extra(HudExtras.SPEAKER),if(palette.safeGlass || palette.sliderTheme!=2)null else rawShader)
            lastShape.set(shape);return
        }
        if(horizontalBar){drawHorizontal(c);return}
        val t = expanded.coerceIn(0f,1f); val vis = shown.coerceIn(0f,1f)
        // Recompute geometry so refraction, rim, fill and icon all follow the stretch.
        val elastic = (stretch*palette.motionFactor(palette.stretchAmount)).coerceIn(-1.12f,1.12f)
        // Reference: the lower cap is nearly stationary; the upper cap rises
        // as volume changes and the body expands horizontally from its center.
        val progress = level.coerceIn(0f,1f)
        val expansion = if(horizontalBar)1f else t.coerceIn(0f,1f)
        // Reference motion: the narrow edge rail lengthens as the level rises.
        // At full size retain the existing capsule dimensions and icon alignment.
        val thinWidth=(if(palette.compactSize)7.5f else 8f)-(if(palette.compactSize)2.2f else 2.6f)*abs(elastic).coerceIn(0f,1f)
        val w=dp(if(horizontalBar)40f else lerp(thinWidth,if(palette.compactSize)52f else 58f,expansion)-1.4f*abs(elastic)*expansion)
        val baseH=dp(if(horizontalBar)184f else lerp(if(palette.compactSize)118f+18f*progress else 124f+20f*progress,if(palette.compactSize)154f+6f*progress else 166f+7f*progress,expansion))
        val strength=lerp(1.65f,1f,expansion)
        val up=if(horizontalBar)0f else max(elastic,0f)*dp(17f)*strength
        val down=if(horizontalBar)0f else max(-elastic,0f)*dp(17f)*strength
        val anchor=dp(if(palette.compactSize)194f else 198f)
        val bottom=anchor+down
        val top=anchor-baseH-up
        val squeeze=holdSqueeze.coerceIn(0f,1f)
        val actualW=w*lerp(.84f,1f,vis)*(1f-.09f*squeeze)
        // The entire shape travels from just outside its own edge. No cross-screen slide.
        val restCenter=dp(lerp(7.5f,if(palette.compactSize)39f else 43f,expansion))
        val fromEdge=lerp(-actualW*.52f,restCenter,vis)
        val centerX=if(rightSide)width-fromEdge else fromEdge
        val cy=(top+bottom)*.5f
        val actualH=(bottom-top)*lerp(.64f,1f,vis)*(1f-.045f*squeeze)
        shape.set(centerX-actualW*.5f,cy-actualH*.5f,centerX+actualW*.5f,cy+actualH*.5f)
        if(palette.shapedBar)ExactIosGeometry.shape(shape,d,width.toFloat(),height.toFloat(),false,rightSide,horizontalVerticalAnchor,expansion,exactHeld,vis,elastic,palette.beta4Glass)
        displaceForPress(vis)
        drawPressDepth(c,vis)
        val h = shape.height()
        val radius = shape.width()*.5f
        val glowPulse=(abs(elastic)*.52f+abs(shapeVelocity)*.08f+edgePulse*.35f).coerceIn(0f,1f)
        edgeGlow.halo(c,shape,radius,false,vis,expansion,progress,glowPulse)
        clip.reset(); clip.addRoundRect(shape,radius,radius,Path.Direction.CW)
        val shader = backgroundShader
        if(shader!=null || rawShader!=null){
            val oldX=loc[0];val oldY=loc[1]
            backdropLocation()
            if(oldX!=loc[0] || oldY!=loc[1])backdropDirty=true
            if(backdropDirty){
                matrix.setScale(1f/scale,1f/scaleY)
                matrix.postTranslate(crop.left-loc[0].toFloat(),crop.top-loc[1].toFloat())
                rawShader?.setLocalMatrix(matrix)
                matrix.setScale(1f/blurScaleX,1f/blurScaleY)
                matrix.postTranslate(crop.left-loc[0].toFloat(),crop.top-loc[1].toFloat())
                shader?.setLocalMatrix(matrix);backdropDirty=false
            }
        }
        if(palette.beta4Glass && portraitLens.draw(c,shape,rawShader,palette,progress,expansion,vis,exactHeld,speaker,audioGlyph)){
            lastShape.set(shape)
            drawVolumeTitle(c,expansion,vis)
            return
        }
        val saved = c.save()
        c.clipPath(clip)
        val fillTop = shape.bottom - h*progress
        val wavePath=liquid.make(shape,progress,motionStyle)
        // A rounded white meniscus on the narrow rail, flat/wave fill on the full capsule.
        val fillPath=if(expansion<.22f && !palette.shapedBar){
            thinFill.reset()
            if(progress>0f){
                fillBounds.set(shape.left,fillTop,shape.right,shape.bottom)
                val cap=min(actualW*.5f,fillBounds.height()*.5f)*.60f*(1f-expansion/.22f)
                thinFill.addRoundRect(fillBounds,cap,cap,Path.Direction.CW)
            }
            thinFill
        }else wavePath
        p.style=Paint.Style.FILL
        val opacity=(vis*255).toInt()
        val optical=drawHudMaterial(c,radius,opacity)
        p.color=GlassMaterial.hudFill(palette,opacity,optical)
        c.drawPath(fillPath,p)
        if(expansion>.35f)liquid.particles(c,shape,progress,motionStyle,vis*expansion)
        if(expansion>.72f)drawPercentage(c,fillPath,shape.centerX(),shape.top+dp(22f),(opacity*((expansion-.72f)/.28f).coerceIn(0f,1f)).toInt())
        c.restoreToCount(saved)
        GlassMaterial.hudEdge(c,p,shape,radius,opacity,d,palette,expansion)
        edgeGlow.rim(c,shape,radius,false,vis,expansion,progress,glowPulse)
        lastShape.set(shape)
        if (expansion>.35f && vis>.01f) {
            val iconReveal=((expansion-.35f)/.65f).coerceIn(0f,1f)
            val a=vis*iconReveal*iconReveal*(3f-2f*iconReveal)
            val centerX=shape.centerX()
            val centerY=shape.bottom-h*(if(palette.shapedBar).16f else .19f)
            val inFill=((centerY-fillTop)/dp(18f)+.5f).coerceIn(0f,1f)
            p.color=if(inFill>.5f)VolumePalette.filledIcon(palette,(a*245).toInt()) else VolumePalette.icon(palette,Color.argb((a*245).toInt(),242,242,245))
            val iconSave=c.save()
            c.clipPath(clip)
            speaker.drawStyled(c,centerX,centerY,if(palette.shapedBar)shape.width()*.0155f else dp(if(horizontalBar).68f else .84f)*expansion,level,p.color,audioGlyph,palette.extra(HudExtras.SPEAKER))
            c.restoreToCount(iconSave)
        }
        drawVolumeTitle(c,expansion,vis)
    }
    private fun syncGlassBackdrop(){
        val oldX=loc[0];val oldY=loc[1];backdropLocation()
        if(oldX!=loc[0] || oldY!=loc[1])backdropDirty=true
        if(backdropDirty){
            matrix.setScale(1f/scale,1f/scaleY);matrix.postTranslate(crop.left-loc[0].toFloat(),crop.top-loc[1].toFloat());rawShader?.setLocalMatrix(matrix)
            matrix.setScale(1f/blurScaleX,1f/blurScaleY);matrix.postTranslate(crop.left-loc[0].toFloat(),crop.top-loc[1].toFloat());backgroundShader?.setLocalMatrix(matrix);backdropDirty=false
        }
    }
    private fun drawLandscapeGlass(c:Canvas){
        syncGlassBackdrop()
        val geometry=landscapeGlass.draw(c,RectF(0f,0f,width.toFloat(),height.toFloat()),level,target,shown,stretch,velocity,backgroundShader,rawShader,audioGlyph,routePressed,holdSqueeze,showTarget==0f,liveHud=!previewBackdrop)
        shape.set(geometry.track);lastShape.set(shape)
    }
    private fun handleLandscapeGlass(e:MotionEvent):Boolean{
        val geometry=LandscapeGlassGeometry.layout(RectF(0f,0f,width.toFloat(),height.toFloat()),shown.coerceIn(0f,1f),palette.landscapeShowRouteButton,palette.landscapeShowLabel,level,stretch*palette.motionFactor(palette.stretchAmount),holdSqueeze,horizontalAnchor,horizontalVerticalAnchor,showTarget==0f,palette.compactSize)
        if(e.actionMasked==MotionEvent.ACTION_DOWN){
            if(broken || showTarget==0f || shown<.12f)return false
            if(palette.landscapeShowRouteButton && geometry.route.contains(e.x,e.y)){
                doubleTap.reset();routePressed=true;routePointer=e.getPointerId(0);onExpandedByTouch?.invoke();invalidate();return true
            }
            if(!geometry.track.contains(e.x,e.y)){doubleTap.reset();return false}
            removeCallbacks(openAfterHaptic)
            landscapePointer=e.getPointerId(0);tapDownAt=e.eventTime;dragging=true;holdTarget=1f;hasDragged=false;downX=e.x;downY=e.y;downLevel=target;lastDragFraction=target
            onExpandedByTouch?.invoke();removeCallbacks(compact)
            removeCallbacks(longPress);postDelayed(longPress,430L);start();return true
        }
        if(routePressed){
            val index=e.findPointerIndex(routePointer)
            val ended=e.actionMasked==MotionEvent.ACTION_UP || (e.actionMasked==MotionEvent.ACTION_POINTER_UP && e.getPointerId(e.actionIndex)==routePointer)
            if(ended || e.actionMasked==MotionEvent.ACTION_CANCEL || index<0){
                val click=palette.landscapeShowRouteButton && ended && index>=0 && geometry.route.contains(e.getX(index),e.getY(index))
                routePressed=false;routePointer=-1;invalidate();onAdjustmentFinished?.invoke()
                if(click){performClick();onRouteClick?.invoke()}
            }
            return true
        }
        if(landscapePointer<0)return false
        val index=e.findPointerIndex(landscapePointer)
        val ended=e.actionMasked==MotionEvent.ACTION_UP || (e.actionMasked==MotionEvent.ACTION_POINTER_UP && e.getPointerId(e.actionIndex)==landscapePointer)
        if(ended || e.actionMasked==MotionEvent.ACTION_CANCEL || index<0){
            removeCallbacks(longPress)
            if(e.actionMasked==MotionEvent.ACTION_CANCEL){removeCallbacks(openAfterHaptic);holdTarget=0f}
            val tap=ended && e.actionMasked==MotionEvent.ACTION_UP && !hasDragged && !longFired && dragging
            landscapePointer=-1;dragging=false;longFired=false;holdTarget=0f;stretchTarget=0f;stretchUntil=0L;start()
            if(tap)finishTap(e)else doubleTap.reset()
            onAdjustmentFinished?.invoke();return true
        }
        if(e.actionMasked==MotionEvent.ACTION_MOVE && dragging){
            val x=e.getX(index)
            if(abs(x-downX)>dp(4f) || abs(e.getY(index)-downY)>dp(8f)){hasDragged=true;doubleTap.reset();removeCallbacks(longPress)}
            if(hasDragged){
                val raw=downLevel+(x-downX)/geometry.track.width().coerceAtLeast(1f)
                val next=raw.coerceIn(0f,1f);val delta=next-lastDragFraction;lastDragFraction=next
                if(abs(delta)>.0005f){
                    stretchTarget=sign(delta)*(.22f+abs(delta)*18f).coerceAtMost(1f);stretchUntil=SystemClock.uptimeMillis()+150L
                }
                adjust(next);start();invalidate()
            }
        }
        return true
    }
    private fun drawHorizontal(c:Canvas){
        val vis=shown.coerceIn(0f,1f)
        val progress=level.coerceIn(0f,1f)
        val elastic=(stretch*palette.motionFactor(palette.stretchAmount)).coerceIn(-1f,1f)
        // Same compact state and spring as the portrait rail, rotated into landscape.
        val expansion=expanded.coerceIn(0f,1f)
        val exiting=showTarget==0f
        HorizontalHudMotion.shape(shape,d,width.toFloat(),height.toFloat(),progress,expansion,vis,elastic,holdSqueeze,horizontalAnchor,horizontalVerticalAnchor,exiting,palette.compactSize)
        if(palette.shapedBar)ExactIosGeometry.shape(shape,d,width.toFloat(),height.toFloat(),true,rightSide,horizontalVerticalAnchor,expansion,exactHeld,vis,elastic)
        else if(palette.portraitLandscape)ClassicLandscapeGeometry.shape(shape,d,height.toFloat(),progress,expansion,vis,elastic,holdSqueeze,horizontalVerticalAnchor,palette.compactSize)
        displaceForPress(vis)
        drawPressDepth(c,vis)
        val actualH=shape.height()
        val actualY=shape.centerY()
        val radius=actualH/2f
        val glowPulse=(abs(elastic)*.52f+abs(shapeVelocity)*.08f+edgePulse*.35f).coerceIn(0f,1f)
        edgeGlow.halo(c,shape,radius,true,vis,expansion,progress,glowPulse)
        val opacity=(vis*255).toInt()
        val shader=backgroundShader
        val oldX=loc[0];val oldY=loc[1];backdropLocation()
        if(oldX!=loc[0] || oldY!=loc[1])backdropDirty=true
        if(backdropDirty){
            matrix.setScale(1f/scale,1f/scaleY);matrix.postTranslate(crop.left-loc[0].toFloat(),crop.top-loc[1].toFloat());rawShader?.setLocalMatrix(matrix)
            matrix.setScale(1f/blurScaleX,1f/blurScaleY);matrix.postTranslate(crop.left-loc[0].toFloat(),crop.top-loc[1].toFloat());shader?.setLocalMatrix(matrix);backdropDirty=false
        }
        clip.reset();clip.addRoundRect(shape,radius,radius,Path.Direction.CW)
        val wave=liquid.makeHorizontal(shape,progress,motionStyle)
        val fill=if(expansion<.22f && !palette.shapedBar){
            thinFill.reset()
            if(progress>0f){fillBounds.set(shape.left,shape.top,shape.left+shape.width()*progress,shape.bottom)
                val cap=min(actualH*.5f,fillBounds.width()*.5f)*.60f*(1f-expansion/.22f);thinFill.addRoundRect(fillBounds,cap,cap,Path.Direction.CW)}
            thinFill
        }else wave
        val saved=c.save();c.clipPath(clip)
        val optical=drawHudMaterial(c,radius,opacity)
        p.color=GlassMaterial.hudFill(palette,opacity,optical);c.drawPath(fill,p)
        if(expansion>.35f){
            liquid.horizontalParticles(c,shape,progress,motionStyle,vis*expansion)
            val iconReveal=((expansion-.35f)/.65f).coerceIn(0f,1f)
            val ia=(opacity*iconReveal*iconReveal*(3f-2f*iconReveal)).toInt()
            val ix=if(palette.shapedBar)shape.left+shape.width()*.16f else if(palette.portraitLandscape)shape.left+shape.width()*.19f else shape.left+actualH*.54f
            val iconScale=if(palette.shapedBar)actualH*.0155f else dp(.84f)*(actualH/dp(58f)).coerceIn(.4f,1f)*if(palette.portraitLandscape)expansion else 1f
            val light=VolumePalette.icon(palette,Color.argb(ia,242,242,245))
            val dark=VolumePalette.filledIcon(palette,ia)
            val e=c.save();c.clipOutPath(fill);speaker.drawStyled(c,ix,actualY,iconScale,level,light,audioGlyph,palette.extra(HudExtras.SPEAKER));c.restoreToCount(e)
            val f=c.save();c.clipPath(fill);speaker.drawStyled(c,ix,actualY,iconScale,level,dark,audioGlyph,palette.extra(HudExtras.SPEAKER));c.restoreToCount(f)
        }
        if(expansion>.72f)drawPercentage(c,fill,shape.right-dp(25f),actualY,(opacity*((expansion-.72f)/.28f).coerceIn(0f,1f)).toInt())
        c.restoreToCount(saved)
        GlassMaterial.hudEdge(c,p,shape,radius,opacity,d,palette,expansion)
        edgeGlow.rim(c,shape,radius,true,vis,expansion,progress,glowPulse);lastShape.set(shape)
        drawVolumeTitle(c,expansion,vis)
    }
    private val touchGate=SingleTouchGate()
    fun handle(e: MotionEvent): Boolean = touchGate.dispatch(e, ::handleSingleTouch)
    private fun handleSingleTouch(e: MotionEvent): Boolean {
        if(palette.exactLandscapeMode)return handleLandscapeGlass(e)
        when(e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if(broken || showTarget==0f || shown<.12f)return false
                val compactHit=compactMode && if(horizontalBar)
                    e.x>=shape.left-dp(10f) && e.x<=shape.right+dp(10f) && abs(e.y-shape.centerY())<=dp(24f)
                else e.y>=shape.top-dp(10f) && e.y<=shape.bottom+dp(10f) && abs(e.x-shape.centerX())<=dp(24f)
                if(!shape.contains(e.x,e.y) && !compactHit){doubleTap.reset();return false}
                val wasCompact=compactMode
                tapDownAt=e.eventTime
                dragging=true;compactTouch=wasCompact;temporaryExpansion=false;presses=0;edgePulseTarget=0f;edgeUntil=0L
                onExpandedByTouch?.invoke();removeCallbacks(compact)
                if(!wasCompact || !palette.holdExpand){compactMode=false;expandTarget=1f;if(wasCompact)titleVisible=true}
                hasDragged=false;downX=e.x;downY=e.y;downLevel=target;lastDragFraction=target;longFired=false
                removeCallbacks(longPress);removeCallbacks(openAfterHaptic);removeCallbacks(expandThin)
                if(wasCompact){if(palette.holdExpand)postDelayed(expandThin,if(palette.shapedBar)180L else 220L)} else postDelayed(longPress,430L)
                start(); return true
            }
            MotionEvent.ACTION_MOVE -> {
                if(dragging) {
                    if((if(horizontalBar)abs(e.x-downX) else abs(e.y-downY))>dp(6f) || (if(horizontalBar)abs(e.y-downY) else abs(e.x-downX))>dp(12f)) { hasDragged=true; doubleTap.reset();removeCallbacks(longPress);removeCallbacks(expandThin);compactMode=false;expandTarget=1f;if(compactTouch){titleVisible=true;if(palette.holdExpand && !palette.keepFull)temporaryExpansion=true} }
                    if(hasDragged) {
                        // Use the fitted travel, independent of the current spring pose.
                        val travel=if(palette.beta4Glass)
                            ExactIosGeometry.GLASS_HELD_LENGTH*ExactIosGeometry.portraitUnit(width.toFloat(),height.toFloat())
                        else dp(if(palette.compactSize)156f else 170f)
                        val raw=downLevel+if(horizontalBar)(e.x-downX)/travel else (downY-e.y)/travel
                        val next=raw.coerceIn(0f,1f)
                        val delta=next-lastDragFraction;lastDragFraction=next
                        if(palette.beta4Glass){
                            // A stationary finger beyond an endpoint still holds the pull.
                            val overshoot=raw-next
                            stretchTarget=sign(overshoot)*(1f-exp(-abs(overshoot)*5f))
                            stretchUntil=if(overshoot==0f)0L else Long.MAX_VALUE
                        }else{
                            when {
                                raw>1f -> stretchTarget=(1f-exp(-(raw-1f)*4f))
                                raw<0f -> stretchTarget=-(1f-exp(raw*4f))
                                abs(delta)>.001f -> stretchTarget=sign(delta)*(.22f+abs(delta)*7f).coerceAtMost(.85f)
                            }
                            if(abs(delta)>.001f || raw !in 0f..1f)stretchUntil=SystemClock.uptimeMillis()+110L
                        }
                        // The setter/readback updates target; the display spring is
                        // never assigned a new level directly by a touch event.
                        adjust(next);start();invalidate()
                    }
                    return true
                }
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longPress);removeCallbacks(expandThin)
                if(compactTouch && !hasDragged && e.actionMasked==MotionEvent.ACTION_UP && !palette.holdExpand){compactMode=false;expandTarget=1f;titleVisible=true;start()}
                finishTemporaryExpansion()
                compactTouch=false
                if(longFired) {
                    doubleTap.reset();longFired=false
                    if(e.actionMasked==MotionEvent.ACTION_CANCEL){removeCallbacks(openAfterHaptic);holdTarget=0f;start()}
                    onAdjustmentFinished?.invoke()
                    return true
                }
                if(dragging) {
                    dragging=false; stretchTarget=0f; stretchUntil=0L; start()
                    
                    if(hasDragged && e.actionMasked==MotionEvent.ACTION_UP) {
                        shrinkToEdge()
                        onAdjustmentFinished?.invoke()
                    }
                    else if(!hasDragged && e.actionMasked==MotionEvent.ACTION_UP) {performClick();finishTap(e);if(palette.beta4Glass && !palette.keepFull)scheduleCompact(450L);onAdjustmentFinished?.invoke()}
                    else if(e.actionMasked==MotionEvent.ACTION_CANCEL){doubleTap.reset();onAdjustmentFinished?.invoke()}
                    return true
                }
            }
        }
        return false
    }
    override fun performClick(): Boolean { super.performClick(); return true }
}


/** Cancel once on a second finger. Never transfer volume control to another pointer. */
internal class SingleTouchGate {
    private var blocked=false
    fun dispatch(event:MotionEvent, handle:(MotionEvent)->Boolean):Boolean {
        if(event.actionMasked==MotionEvent.ACTION_DOWN)blocked=false
        if(blocked)return true
        if(event.pointerCount<=1)return handle(event)
        blocked=true
        val cancel=MotionEvent.obtain(event)
        try {
            cancel.action=MotionEvent.ACTION_CANCEL
            handle(cancel)
        } finally {
            cancel.recycle()
        }
        return true
    }
}
