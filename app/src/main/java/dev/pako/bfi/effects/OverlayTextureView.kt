package dev.pako.bfi.effects

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView

/** Render inside the trusted accessibility window; SurfaceView adds an untrusted input-occluding layer on the Nova. */
class OverlayTextureView(context: Context, val engine: EffectRenderer, private val ready:(OverlayTextureView)->Unit={}) : TextureView(context), TextureView.SurfaceTextureListener {
    private val thread=HandlerThread("Shader output").apply{start()}
    private val gl=Handler(thread.looper)
    private val requests=RenderRequests()
    internal val cadence=RenderCadence()
    @Volatile internal var expectedPresentationNanos=0L
    @Volatile private var closing=false
    private var eglDisplay: EGLDisplay?=null
    private var eglContext: EGLContext?=null
    private var eglSurface: EGLSurface?=null
    private var output: Surface?=null
    private var ownedTexture: SurfaceTexture?=null
    private var presentationTimeSupported=false
    init {
        isOpaque=false;isClickable=false;isFocusable=false;surfaceTextureListener=this
        engine.renderRequested={requestRender(System.nanoTime())}
    }
    override fun onSurfaceTextureAvailable(texture: SurfaceTexture,width: Int,height: Int) {
        ownedTexture=texture
        try { ready(this) }
        catch(error:Exception) { engine.reportFailure("Output setup failed: ${error.message}");return }
        gl.post {
            if(closing)return@post
            try {
                val d=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
                check(d!=EGL14.EGL_NO_DISPLAY){"No EGL display"};eglDisplay=d
                check(EGL14.eglInitialize(d,IntArray(2),0,IntArray(2),0)){"EGL initialization failed"}
                val attrs=intArrayOf(EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,EGL14.EGL_ALPHA_SIZE,8,
                    EGL14.EGL_RENDERABLE_TYPE,0x40,EGL14.EGL_SURFACE_TYPE,EGL14.EGL_WINDOW_BIT,EGL14.EGL_NONE)
                val configs=arrayOfNulls<EGLConfig>(1);val count=IntArray(1)
                check(EGL14.eglChooseConfig(d,attrs,0,configs,0,1,count,0)&&count[0]>0){"No translucent EGL config"}
                val c=EGL14.eglCreateContext(d,configs[0],EGL14.EGL_NO_CONTEXT,intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION,3,EGL14.EGL_NONE),0)
                check(c!=EGL14.EGL_NO_CONTEXT){"EGL context failed"};eglContext=c
                output=Surface(texture)
                val s=EGL14.eglCreateWindowSurface(d,configs[0],output,intArrayOf(EGL14.EGL_NONE),0)
                check(s!=EGL14.EGL_NO_SURFACE){"EGL surface failed"};eglSurface=s
                check(EGL14.eglMakeCurrent(d,s,s,c)){"EGL makeCurrent failed"}
                presentationTimeSupported=EGL14.eglQueryString(d,EGL14.EGL_EXTENSIONS)?.split(' ')?.contains("EGL_ANDROID_presentation_time")==true
                engine.onSurfaceCreated(null,null);engine.onSurfaceChanged(null,width,height)
                draw()
            } catch(e: Exception) { engine.reportFailure("Output setup failed: ${e.message}") }
        }
    }
    fun requestRender(frame:Long=engine.now,presentation:Long=0,slot:Long=-1) {
        if(closing)return
        if(!requests.offer(RenderRequest(frame,presentation,slot,System.nanoTime()))){cadence.dropped();return}
        gl.post {
            val request=requests.take()?:return@post
            if(!closing){engine.now=request.frame;engine.presentationSlot=request.slot;engine.presentationTarget=request.presentation;draw(request.frame,request.requestedAt)}
        }
    }
    private fun draw(requestedFrame:Long=0,requestedAt:Long=0) {
        val d=eglDisplay?:return;val s=eglSurface?:return
        try {
            val consumed=engine.now;val began=System.nanoTime()
            engine.onDrawFrame(null)
            if(presentationTimeSupported && engine.phase=="crt") {
                // TextureView schedules display; avoid a second vendor pacing wait on automatic timestamps.
                val target=nextOutputPresentation(expectedPresentationNanos,System.nanoTime(),(1e9/engine.hz).toLong().coerceAtLeast(1))
                check(EGLExt.eglPresentationTimeANDROID(d,s,target)){"Output presentation time failed"}
                engine.presentationTarget=target
            }
            check(EGL14.eglSwapBuffers(d,s)){"Output swap failed"}
            engine.onFrameSubmitted()
            cadence.record(requestedFrame,consumed,requestedAt,began,System.nanoTime(),engine.lastBlack,engine.presentationTarget)
        } catch(e: Exception){engine.reportFailure("Output stopped: ${e.message}")}
    }
    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture,width: Int,height: Int) {
        gl.post { if(!closing)engine.onSurfaceChanged(null,width,height) }
    }
    override fun onSurfaceTextureUpdated(texture: SurfaceTexture){cadence.updated(System.nanoTime())}
    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean { close();return false }
    fun close() {
        if(closing)return
        closing=true
        engine.renderRequested={}
        gl.post {
            try { if(eglContext!=null)engine.release() }
            finally {
                eglDisplay?.let { d ->
                    EGL14.eglMakeCurrent(d,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT)
                    eglSurface?.let{EGL14.eglDestroySurface(d,it)}
                    eglContext?.let{EGL14.eglDestroyContext(d,it)}
                    EGL14.eglTerminate(d)
                }
                output?.release();output=null
                ownedTexture?.release();ownedTexture=null
                eglSurface=null;eglContext=null;eglDisplay=null
                thread.quitSafely()
            }
        }
    }
}
