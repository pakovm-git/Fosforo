package dev.pako.bfi.effects

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.view.Choreographer
import android.view.SurfaceControl
import android.view.View
import org.lsposed.hiddenapibypass.HiddenApiBypass

/** One black buffer in its own trusted window; vsync changes alpha without redrawing buffers. */
@android.annotation.TargetApi(33)
internal class NativeBfiView(context: Context, private val output: OverlayTextureView, private val ready:()->Unit) : View(context) {
    private val choreographer = Choreographer.getInstance()
    private var surface:SurfaceControl?=null
    private var transaction:SurfaceControl.Transaction?=null
    private var clock: PresentationClock? = null
    private var clockHz=0.0
    private var active=true
    private var running = false
    private var black = false
    private val callback = object : Choreographer.VsyncCallback {
        override fun onVsync(data: Choreographer.FrameData) {
            if (!running) return
            try {
                if(clockHz!=output.engine.hz){clockHz=output.engine.hz;clock=PresentationClock(1e9/clockHz)}
                val timeline=data.preferredFrameTimeline
                val target=timeline.expectedPresentationTimeNanos
                output.expectedPresentationNanos=target
                black=Session.bfi && output.engine.hz>=100 && Session.pattern.blackAt(clock!!.slot(target))
                val control=checkNotNull(surface).also{check(it.isValid){"Blackout window lost"}}
                val update=checkNotNull(transaction).setAlpha(control,if(black)1f else 0f)
                // shortcut: private API on API33; use public setFrameTimeline when minSdk reaches 36.
                HiddenApiBypass.invoke(SurfaceControl.Transaction::class.java,update,"setFrameTimelineVsync",timeline.vsyncId)
                update.apply()
                output.cadence.blackout(target,black)
            } catch(error:Exception) { close();output.engine.reportFailure("Blackout stopped: ${error.message}");return }
            choreographer.postVsyncCallback(this)
        }
    }
    init { isClickable = false; isFocusable = false; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        clockHz=output.engine.hz;clock = PresentationClock(1e9 / clockHz)
    }
    override fun onDetachedFromWindow() {
        close();transaction?.close();transaction=null;surface=null
        super.onDetachedFromWindow()
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.BLACK)
        output.cadence.nativeDraw(0,true)
        if(surface==null)try {
            val control=CaptureExclusion.surface(this)
            val update=SurfaceControl.Transaction()
            transaction=update;surface=control
            update.setAlpha(control,0f).apply()
            ready()
            if(active)resume()
        } catch(error:Exception) { close();output.engine.reportFailure("Blackout setup failed: ${error.message}") }
    }
    fun drawForInspection(canvas:Canvas){if(black)canvas.drawColor(Color.BLACK)}
    fun resume() { active=true;if(!running && surface!=null){running=true;choreographer.postVsyncCallback(callback)} }
    fun close() { active=false;running = false; choreographer.removeVsyncCallback(callback) }
}
