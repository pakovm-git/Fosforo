package dev.pako.bfi.effects

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.SystemClock
import android.view.Surface
import android.view.WindowManager
import dev.pako.bfi.state.*

/** Retains one capture/output pair across app-scope pauses; the runtime owns enabled intent. */
@android.annotation.TargetApi(33)
class EffectsSession(private val context:Context,private val runtime:BfiRuntime,private val main:Handler) {
    private var engine:EffectRenderer?=null
    private var projection:MediaProjection?=null
    private var projectionCallback:MediaProjection.Callback?=null
    private var virtual:VirtualDisplay?=null
    private var captureSurface:Surface?=null // Borrowed; the GL renderer owns and releases it.
    private var gate=ContinuousGate()
    private var epoch:Epoch?=null
    private var excluded=false
    private var haveFrame=false
    private var closed=false
    private var sourceW=0;private var sourceH=0
    private var lastAccepted=0L
    private val watchdog=object:Runnable {
        override fun run(){
            val current=epoch?:return
            if(closed || !runtime.accepts(current) || projection==null)return
            if(gate.stalled(haveFrame,SystemClock.elapsedRealtime()-lastAccepted)){fail("Capture did not produce or process a frame · CRT stopped safely");return}
            if(EffectAccessibilityService.instance==null){fail("Accessibility disconnected · effects are off");return}
            main.postDelayed(this,100)
        }
    }
    var error:String?=null;private set
    fun sync() {
        val settings=runtime.state.settings
        Session.temporalEffect=if(settings.bfiEnabled && runtime.bfiRateAvailable())TemporalEffect.BFI else TemporalEffect.OFF
        Session.pattern=effectivePattern(settings,runtime.state.effectivePattern,runtime.foregroundPackage)
        val shader=settings.shaderFor(runtime.foregroundPackage)
        Session.shader=ShaderState(shader.id,shader.values)
        engine?.hz=runtime.display()?.refreshRate?.toDouble()?:60.0
        engine?.renderRequested?.invoke()
    }
    fun render(next:Epoch) {
        if(closed || !runtime.accepts(next))return
        epoch=next;sync()
        lastAccepted=SystemClock.elapsedRealtime()
        main.removeCallbacks(watchdog);main.postDelayed(watchdog,100)
        try {
            if(engine==null)create()
            virtual?.surface=captureSurface
            EffectAccessibilityService.instance?.resumeClock()
            val target=if(runtime.state.settings.requestRefresh)runtime.resolved(runtime.state.settings) else null
            EffectAccessibilityService.instance?.visible(haveFrame,target?.id?:0)?:error("Accessibility disconnected")
            if(haveFrame)reportFrame(next)
        }catch(error:Exception){fail(error.message?:"Effects unavailable")}
    }
    private fun reportFrame(next:Epoch) {
        val hz=runtime.display()?.refreshRate?.toDouble()?:0.0
        val target=if(runtime.state.settings.requestRefresh)runtime.resolved(runtime.state.settings) else null
        runtime.observed(next,hz,if(target==null)RequestOutcome.OFF else if(kotlin.math.abs(hz-target.hz)<=.1)RequestOutcome.APPLIED else RequestOutcome.OVERRIDDEN)
        runtime.firstFrame(next)
    }
    private fun create() {
        val overlay=checkNotNull(EffectAccessibilityService.instance){"Enable BFI accessibility"}
        val crt=runtime.state.settings.crtEnabled && !runtime.crtNeedsRestart
        val captureGate=ContinuousGate()
        gate=captureGate;excluded=false;haveFrame=!crt
        fun dispatch(action:()->Unit) {
            main.post { if(!closed && gate===captureGate && !captureGate.stopped)action() }
        }
        val renderer=EffectRenderer(context,
            inputReady={surface->dispatch { try { captureSurface=surface;if(excluded)attachCapture(surface) }catch(error:Exception){fail("Capture stopped: ${error.message}")} }},
            frameAvailable={timestamp->dispatch { if(captureGate.observe(timestamp,false))lastAccepted=SystemClock.elapsedRealtime() }},
            processed={dispatch { processed() }},
            failure={message->dispatch { fail(message) }}).apply {
            phase=if(crt)"crt" else "bfi";hz=runtime.display()?.refreshRate?.toDouble()?:60.0
        }
        engine=renderer
        if(crt) {
            val consent=checkNotNull(runtime.captureConsent){"Screen capture consent required"}
            runtime.captureConsent=null
            projection=context.getSystemService(MediaProjectionManager::class.java).getMediaProjection(Activity.RESULT_OK,consent)
            val callback=object:MediaProjection.Callback(){override fun onStop(){
                if(!closed && gate===captureGate && !captureGate.stopped)fail("Android ended screen capture")
            }}
            projectionCallback=callback
            checkNotNull(projection){"Screen capture unavailable"}.registerCallback(callback,main)
            runtime.captureActive=true
            val bounds=overlay.getSystemService(WindowManager::class.java).currentWindowMetrics.bounds
            sourceW=bounds.width();sourceH=bounds.height()
        }
        overlay.show(renderer) { view ->
            if(crt && gate===captureGate && !captureGate.stopped){
                CaptureExclusion.apply(view);excluded=true
                captureSurface?.let{attachCapture(it)}
            }
        }
    }
    private fun attachCapture(surface:Surface) {
        check(excluded){"Output capture exclusion is not ready"}
        check(engine?.captureSize()==(sourceW to sourceH)){"Capture dimensions changed: start CRT again"}
        captureSurface=surface
        val target=if(epoch!=null)surface else null
        if(virtual==null)virtual=checkNotNull(projection).createVirtualDisplay("BFI CRT capture",sourceW,sourceH,context.resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,target,null,main)
        else virtual!!.surface=target
    }
    private fun processed() {
        if(closed || !gate.processed())return
        haveFrame=true
        val current=epoch?:return
        if(runtime.accepts(current) && runtime.state.phase==Phase.STARTING) {
            try { EffectAccessibilityService.instance?.visible(true,if(runtime.state.settings.requestRefresh)runtime.resolved(runtime.state.settings)?.id?:0 else 0)
                ?:error("Accessibility disconnected"); reportFrame(current) }
            catch(error:Exception){fail(error.message?:"Output unavailable")}
        }
    }
    fun pause() {
        epoch=null;main.removeCallbacks(watchdog)
        virtual?.surface=null
        EffectAccessibilityService.instance?.visible(false);EffectAccessibilityService.instance?.pauseClock()
    }
    fun locked() {
        if(projection==null)return
        releaseOutput()
        runtime.captureLostForLock()
    }
    fun displayChanged(rotationChanged:Boolean) {
        if(rotationChanged && projection!=null){fail("Screen rotated: start CRT again");return}
        sync()
    }
    private fun fail(message:String) {
        if(closed)return
        error=message;android.util.Log.e("BfiEffects",message)
        runtime.stop(Reason.CAPTURE)
    }
    private fun releaseOutput() {
        epoch=null;main.removeCallbacks(watchdog);gate.stop()
        virtual?.release();virtual=null;captureSurface=null
        val old=projection;projection=null
        projectionCallback?.let{old?.unregisterCallback(it)};projectionCallback=null;old?.stop()
        runtime.captureActive=false
        EffectAccessibilityService.instance?.remove();engine=null;haveFrame=false;excluded=false
    }
    fun close(){if(closed)return;closed=true;releaseOutput()}
}
