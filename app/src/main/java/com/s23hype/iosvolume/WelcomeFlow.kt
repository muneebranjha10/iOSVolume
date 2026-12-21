package com.s23hype.iosvolume

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.widget.*
import kotlin.math.*

internal class WelcomeFlow(private val activity:Activity){
    companion object{
        const val DESIGN_NOTICE="The iPhone volume display inspired Faderfin’s design. Faderfin is independent and has no affiliation with or endorsement from Apple Inc."
        const val TRADEMARK_NOTICE="Apple and iPhone are trademarks of Apple Inc."
        private const val CHANNEL="https://t.me/s23_hype"
        fun openChannel(activity:Activity){
            runCatching{activity.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(CHANNEL)))}
                .onFailure{Toast.makeText(activity,CHANNEL,Toast.LENGTH_LONG).show()}
        }
    }
    private val prefs=activity.getSharedPreferences("onboarding",Context.MODE_PRIVATE)
    private var dialog:Dialog?=null
    private fun dp(v:Int)=(v*activity.resources.displayMetrics.density+.5f).toInt()
    fun dismiss(){dialog?.dismiss();dialog=null}
    fun show(review:Boolean){
        if(activity.isFinishing || activity.isDestroyed)return
        if(review)privacy(true)
        else continueOnboarding()
    }
    private fun continueOnboarding(){
        if(prefs.getInt("privacy_version",0)<1)privacy(false)
        else if(!prefs.getBoolean("setup_complete",false))setup()
        else dismiss()
    }
    private fun label(t:String,size:Float,color:Int=Color.WHITE,medium:Boolean=false)=TextView(activity).apply{
        text=UiText.tr(activity,t);textSize=size;setTextColor(color);gravity=Gravity.CENTER
        typeface=Typeface.create(if(medium)"sans-serif-medium" else "sans-serif",Typeface.NORMAL)
    }
    private fun button(title:String,primary:Boolean,click:()->Unit)=Button(activity).apply{
        text=UiText.tr(activity,title);isAllCaps=false;textSize=14f;setTextColor(Color.WHITE)
        minHeight=0;minimumHeight=0
        background=AmoledGlass.ripple(context,20f,primary)
        AppMotion.press(this,.95f)
        setOnClickListener{performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);click()}
    }
    private fun page(kind:Int,title:String,description:String,required:Boolean,build:(LinearLayout)->Unit){
        dismiss()
        if(activity.isFinishing || activity.isDestroyed)return
        val d=Dialog(activity,R.style.GlassMotionDialog)
        val shell=LinearLayout(activity).apply{
            orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_HORIZONTAL
            setPadding(dp(18),dp(16),dp(18),dp(18))
            background=AmoledGlass.card(context,32f,true)
        }
        shell.addView(DepthEmblem(activity,kind),LinearLayout.LayoutParams(-1,dp(125)))
        shell.addView(label(title,25f,Color.WHITE,true))
        shell.addView(label(description,14f,0xffc5cedd.toInt()),LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(9);bottomMargin=dp(16)})
        build(shell)
        val scroll=ScrollView(activity).apply{isVerticalScrollBarEnabled=false;addView(shell,FrameLayout.LayoutParams(-1,-2))}
        d.setContentView(scroll);d.setCancelable(!required);d.setCanceledOnTouchOutside(!required)
        d.show()
        d.window?.let{RefreshTarget.apply(it,scroll)}
        d.window?.apply{
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT));addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);setDimAmount(.80f)
            setLayout((activity.resources.displayMetrics.widthPixels-dp(34)).coerceAtMost(dp(420)),WindowManager.LayoutParams.WRAP_CONTENT)
        }
        dialog=d
        // Window animation handles both entrance and dismissal without delaying consent actions.
    }
    private fun privacy(review:Boolean){
        page(1,"Privacy & data","Faderfin 1.5.4\n\n$DESIGN_NOTICE",!review){box->
            box.addView(button("Language",false){UiText.choose(activity)},LinearLayout.LayoutParams(-1,dp(44)).apply{bottomMargin=dp(8)})
            val info=label("• Appearance settings and selected app identifiers are stored on your device.\n\n• SystemUI samples the visible screen in memory for live blur and glass. The module does not save or upload captured frames.\n\n• Audio stream, output device and app playback information are used for volume controls. The module does not record microphone audio.\n\n• No analytics, account or remote data submission is added. Telegram is optional and opens externally. This acknowledgement controls the settings app, not LSPosed activation.",13f,0xffd0d7e3.toInt()).apply{gravity=Gravity.START;setLineSpacing(dp(2).toFloat(),1f)}
            box.addView(info,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(15)})
            box.addView(button(if(review)"Close" else "I understand and agree",true){
                if(review)dismiss()else{prefs.edit().putInt("privacy_version",1).apply();continueOnboarding()}
            },LinearLayout.LayoutParams(-1,dp(51)))
            if(!review)box.addView(button("Decline and exit",false){dismiss();activity.finish()},LinearLayout.LayoutParams(-1,dp(45)).apply{topMargin=dp(8)})
        }
    }
    fun setup(){
        page(0,"Set up Faderfin","1. Enable Faderfin in LSPosed and select System UI only.\n2. Restart System UI or reboot after activation.\n3. Press a volume key to test the bar.",true){box->
            val current=VolumeSettings.local(activity)
            val size=label("Panel size · ${current.portraitScale}%",15f,Color.WHITE,true)
            box.addView(size,LinearLayout.LayoutParams(-1,-2))
            val slider=GlassSeekBar(activity).apply{
                contentDescription="Portrait panel size"
                max=PanelSize.MAX-PanelSize.MIN
                progress=current.portraitScale-PanelSize.MIN
                setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                    override fun onProgressChanged(view:SeekBar?,progress:Int,fromUser:Boolean){
                        size.text="Panel size · ${PanelSize.MIN+progress}%"
                    }
                    override fun onStartTrackingTouch(view:SeekBar?){}
                    override fun onStopTrackingTouch(view:SeekBar?){}
                })
            }
            box.addView(slider,LinearLayout.LayoutParams(-1,dp(48)))
            val locked=Switch(activity).apply{
                text=UiText.tr(activity,"Custom bar on lock screen")
                isChecked=current.lockscreenBar
                setTextColor(Color.WHITE)
                AmoledGlass.styleSwitch(this)
                minHeight=dp(48)
            }
            box.addView(locked,LinearLayout.LayoutParams(-1,-2))
            val status=label("Optional root check reads recent Faderfin messages from System UI on this device. Nothing is saved or uploaded. You can skip it.",13f,0xffbecfe4.toInt())
            status.accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
            box.addView(status,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8)})
            lateinit var check:Button
            check=button("Check System UI with root",false){
                check.isEnabled=false
                status.text="Waiting for superuser permission…"
                Thread({
                    val result=checkSystemUi()
                    activity.runOnUiThread{
                        if(status.isAttachedToWindow && !activity.isDestroyed){
                            status.text=result
                            check.isEnabled=true
                        }
                    }
                },"VolumeSetupCheck").start()
            }
            box.addView(check,LinearLayout.LayoutParams(-1,dp(49)).apply{topMargin=dp(10)})
            box.addView(button("Finish setup",true){
                (activity as MainActivity).applySetup(slider.progress+PanelSize.MIN,locked.isChecked)
                prefs.edit().putBoolean("setup_complete",true).apply()
                dismiss()
            },LinearLayout.LayoutParams(-1,dp(51)).apply{topMargin=dp(8)})
        }
    }

    private fun checkSystemUi():String{
        // Fixed read-only query. No app input, shell preferences or log text is executed.
        val command="""[ "${'$'}(id -u)" = 0 ] || exit 1
            pid=$(pidof -s com.android.systemui) || exit 2
            logcat -d -b main --pid="${'$'}pid" -s iOSVolume:I | tail -n 40
        """.trimIndent()
        return try{
            val proc=ProcessBuilder("su","-c",command).redirectErrorStream(true).start()
            try{
                if(!proc.waitFor(20,java.util.concurrent.TimeUnit.SECONDS))return "Root check timed out. You can continue without it."
                if(proc.exitValue()!=0)return "Root denied or System UI unavailable. Check LSPosed scope, then try again."
                val events=proc.inputStream.bufferedReader().use{it.readLines()}
                for(line in events.asReversed()){
                    when{
                        "Visible lock-screen capsule" in line -> return "System UI confirmed the lock-screen bar."
                        "Visible capsule confirmed" in line -> return "System UI confirmed the custom volume bar."
                        "Keeping stock panel" in line || "Window handoff failed" in line -> return "Samsung kept the stock panel. Try again with media playing and a single audio output."
                        "Unsupported SystemUI" in line -> return "This System UI version did not load the volume hooks."
                        "Samsung volume hooks installed" in line -> return "Module loaded. Press a volume key and check again."
                    }
                }
                "No recent confirmation. Press a volume key and retry. If this persists, check System UI scope in LSPosed."
            }finally{
                if(proc.isAlive)proc.destroyForcibly()
                proc.inputStream.close()
                proc.outputStream.close()
            }
        }catch(_:Exception){"Root unavailable. You can still use the LSPosed module."}
    }
}

/** Layered perspective emblem with animated depth, refraction and specular highlights. */
internal class DepthEmblem(context:Context,private val kind:Int):View(context){
    private val d=resources.displayMetrics.density
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private val rect=RectF()
    private val lens=LiquidMaterial(1f)
    private var phase=0f
    private val emblemTheme=VolumeSettings.local(context).theme
    private var animator:ValueAnimator?=null
    override fun onAttachedToWindow(){
        super.onAttachedToWindow()
        if(!ValueAnimator.areAnimatorsEnabled())return
        animator=ValueAnimator.ofFloat(0f,1f).apply{
            duration=6800L;repeatCount=ValueAnimator.INFINITE;interpolator=LinearInterpolator()
            addUpdateListener{phase=it.animatedValue as Float;postInvalidateOnAnimation()};start()
        }
    }
    override fun onDetachedFromWindow(){animator?.cancel();animator=null;super.onDetachedFromWindow()}
    override fun onDraw(c:Canvas){
        val size=min(width.toFloat(),height.toFloat())*.73f
        if(size<1f)return
        val a=phase*2f*PI.toFloat()
        val saved=c.save();c.translate(width/2f,height/2f+sin(a)*3f*d);c.scale(size/100f,size/100f)
        p.shader=RadialGradient(0f,7f,75f,intArrayOf(0x704278bf,0x004278bf),null,Shader.TileMode.CLAMP)
        p.alpha=255;c.drawCircle(0f,7f,75f,p);p.shader=null
        c.rotate(-8f+sin(a)*7f);c.skew(.08f*cos(a),0f);c.scale(.93f+.07f*cos(a),1f)
        val source=LinearGradient(-55f,-45f,55f,55f,intArrayOf(0xff2e4a77.toInt(),0xff111b2b.toInt(),0xff4b3b69.toInt(),0xff102733.toInt()),null,Shader.TileMode.CLAMP)
        for(i in 8 downTo 1){
            val offset=i*1.1f;rect.set(-44f+offset,-44f+offset,44f+offset,44f+offset)
            p.color=Color.argb(230,12+i*2,20+i*3,34+i*4);c.drawRoundRect(rect,23f,23f,p)
        }
        rect.set(-44f,-44f,44f,44f)
        val theme=emblemTheme
        if(theme!=2 || !lens.draw(c,p,rect,23f,source,255,0x20132137))
            GlassMaterial.surface(c,p,rect,23f,source,theme,255,1f)
        GlassMaterial.edge(c,p,rect,23f,theme,255,1f)
        p.color=0xffe6f4ff.toInt()
        when(kind){
            0->for(i in 0..2){
                val x=-22f+i*22f;val h=40f+12f*sin(a+i*.8f)
                rect.set(x-6f,-h/2,x+6f,h/2)
                p.color=0xff8aa7cd.toInt();c.drawRoundRect(rect,6f,6f,p)
                rect.top=rect.bottom-h*(.48f+.18f*sin(a+i))
                p.color=Color.WHITE;c.drawRoundRect(rect,6f,6f,p)
            }
            1->{
                path.reset();path.moveTo(0f,-27f);path.lineTo(23f,-17f);path.lineTo(20f,7f)
                path.quadTo(16f,22f,0f,30f);path.quadTo(-16f,22f,-20f,7f);path.lineTo(-23f,-17f);path.close()
                c.drawPath(path,p);p.color=0xff20364f.toInt();p.style=Paint.Style.STROKE;p.strokeWidth=4.5f;p.strokeCap=Paint.Cap.ROUND
                c.drawLine(-10f,0f,-2f,9f,p);c.drawLine(-2f,9f,12f,-9f,p);p.style=Paint.Style.FILL
            }
            else->{
                path.reset();path.moveTo(-26f,-3f);path.lineTo(27f,-25f);path.lineTo(16f,27f);path.lineTo(0f,12f);path.lineTo(-10f,20f);path.lineTo(-11f,3f);path.close();c.drawPath(path,p)
                p.color=0xff8db5df.toInt();path.reset();path.moveTo(-11f,3f);path.lineTo(15f,-13f);path.lineTo(0f,12f);path.lineTo(-10f,20f);path.close();c.drawPath(path,p)
            }
        }
        c.restoreToCount(saved)
    }
}
