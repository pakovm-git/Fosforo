package dev.pako.bfi.effects

import android.view.SurfaceControl
import android.view.View
import org.lsposed.hiddenapibypass.HiddenApiBypass

/** Only accepts our attached output View; no global API exemptions or other apps' layers. */
@android.annotation.TargetApi(33)
internal object CaptureExclusion {
    fun surface(view:View):SurfaceControl {
        try {
            val root=checkNotNull(HiddenApiBypass.invoke(View::class.java,view,"getViewRootImpl")){"Output is not attached"}
            val surface=HiddenApiBypass.invoke(root.javaClass,root,"getSurfaceControl") as SurfaceControl
            check(surface.isValid){"Output layer unavailable"}
            return surface // Borrowed from ViewRootImpl; the framework owns it.
        } catch(error:ReflectiveOperationException) {
            throw IllegalStateException("Output layer API unavailable",error)
        } catch(error:LinkageError) {
            throw IllegalStateException("Output layer runtime unsupported",error)
        }
    }
    fun apply(view:View,enabled:Boolean=true) {
        try {
            val surface=surface(view)
            // shortcut: private Android API tested on Nova/API33; use app-window capture on compatible newer OSs.
            SurfaceControl.Transaction().use { transaction ->
                HiddenApiBypass.invoke(SurfaceControl.Transaction::class.java,transaction,"setSkipScreenshot",surface,enabled)
                transaction.apply()
            }
        } catch(error:ReflectiveOperationException) {
            throw IllegalStateException("Capture exclusion API unavailable",error)
        } catch(error:LinkageError) {
            throw IllegalStateException("Capture exclusion runtime unsupported",error)
        }
    }
}
