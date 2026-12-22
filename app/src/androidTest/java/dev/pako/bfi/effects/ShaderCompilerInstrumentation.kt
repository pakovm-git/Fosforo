package dev.pako.bfi.effects

import android.app.Instrumentation
import android.app.Activity
import android.opengl.EGL14.*
import android.opengl.GLES30.*
import android.os.Bundle
import java.nio.ByteBuffer

/** Framework-only device checks: real JNI compiler, driver reflection and rendered pixels. */
class ShaderCompilerInstrumentation:Instrumentation() {
    override fun onCreate(arguments:Bundle?) { super.onCreate(arguments);start() }
    override fun onStart() {
        val result=Bundle()
        try {
            runChecks()
            checkDeveloperIdentity()
            result.putString("stream","Native compiler, resource bindings, block-layout pixels, diagnostics, bundled shaders and developer identity passed.\n")
            finish(Activity.RESULT_OK,result)
        }catch(error:Throwable) {
            result.putString("stream","FAILED: ${error.stackTraceToString()}\n")
            finish(Activity.RESULT_CANCELED,result)
        }
    }
    private fun checkDeveloperIdentity() {
        check(targetContext.packageName=="dev.pako.bfi.fosforo2")
        check(targetContext.applicationInfo.loadLabel(targetContext.packageManager).toString()=="Fosforo-dev")
        val icon=targetContext.applicationInfo.loadIcon(targetContext.packageManager)
        val bitmap=android.graphics.Bitmap.createBitmap(108,108,android.graphics.Bitmap.Config.ARGB_8888)
        try {
            icon.setBounds(0,0,108,108);icon.draw(android.graphics.Canvas(bitmap))
            var red=0
            for(y in 0 until 108)for(x in 0 until 108) {
                val pixel=bitmap.getPixel(x,y)
                if(android.graphics.Color.red(pixel)>android.graphics.Color.green(pixel)*1.5 &&
                    android.graphics.Color.red(pixel)>android.graphics.Color.blue(pixel)*1.5)red++
            }
            check(red>200){"Developer icon must use the red palette"}
        }finally{bitmap.recycle()}
        val activity=startActivitySync(android.content.Intent(targetContext,dev.pako.bfi.MainActivity::class.java)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        try {
            runOnMainSync {
                check(activity.title.toString()=="Fosforo-dev")
                check(activity.findViewById<android.widget.TextView>(dev.pako.bfi.R.id.home_logo).text.toString()=="Fosforo-dev")
                val subtitle=activity.findViewById<android.widget.TextView>(dev.pako.bfi.R.id.build_branch)
                check(subtitle.text.toString()==targetContext.getString(dev.pako.bfi.R.string.build_branch))
                check(subtitle.text.isNotBlank())
            }
        }finally{runOnMainSync{activity.finish()}}
    }
    private fun checkResourceBindings(texture:Int) {
        val input=ByteBuffer.allocateDirect(4*4*4)
        repeat(16){input.put(byteArrayOf(64,128.toByte(),191.toByte(),255.toByte()))};input.position(0)
        glBindTexture(GL_TEXTURE_2D,texture);glTexSubImage2D(GL_TEXTURE_2D,0,0,0,4,4,GL_RGBA,GL_UNSIGNED_BYTE,input)
        val vertex="""
            #pragma stage vertex
            layout(location=0) in vec4 Position;
            void main(){gl_Position=Position;}
            #pragma stage fragment
            layout(location=0) out vec4 color;
        """.trimIndent()
        val first="""
            #version 450
            layout(push_constant) uniform Push {uint FrameCount;float CellSize1;float CellSize;} params;
            $vertex
            layout(set=0,binding=1) uniform sampler2D OriginalHistory0;
            void main(){color=texture(OriginalHistory0,vec2(0.5));color.r+=float(params.FrameCount)*0.125;color.rgb*=params.CellSize1*params.CellSize;}
        """.trimIndent()
        val second="""
            #version 450
            layout(std140,set=0,binding=0) uniform UBO {
                vec4 PassOutputSize0;
                vec4 PassFeedbackSize0;
                vec4 UserSize0;
                vec4 PaletteSize;
                vec4 smallSize;
                vec4 OriginalHistorySize0;
            } global;
            $vertex
            layout(set=0,binding=1) uniform sampler2D PassOutput0;
            layout(set=0,binding=2) uniform sampler2D PassFeedback0;
            layout(set=0,binding=3) uniform sampler2D User0;
            void main(){
                color=vec4(texture(PassOutput0,vec2(0.5)).r,texture(PassFeedback0,vec2(0.5)).g,texture(User0,vec2(1.25,0.5)).r,1.0);
                if(global.PassOutputSize0.x!=2.0 || global.PassOutputSize0.z!=0.5 || global.PassFeedbackSize0.y!=2.0 ||
                    global.UserSize0.x!=2.0 || global.UserSize0.y!=1.0 || global.PaletteSize.z!=0.5 || global.smallSize.x!=2.0 || global.OriginalHistorySize0.x!=4.0)
                    color=vec4(0.0);
            }
        """.trimIndent()
        val palette=android.graphics.Bitmap.createBitmap(2,1,android.graphics.Bitmap.Config.ARGB_8888)
        val bytes=java.io.ByteArrayOutputStream()
        try {
            palette.setPixel(0,0,android.graphics.Color.RED);palette.setPixel(1,0,android.graphics.Color.BLUE)
            check(palette.compress(android.graphics.Bitmap.CompressFormat.PNG,100,bytes))
        }finally{palette.recycle()}
        val choice=ShaderChoice("bindings_test","Indexed bindings test","bindings.slangp")
        val definition=ShaderDefinition(choice,listOf(ShaderPass("first.slang",first),ShaderPass("second.slang",second)),listOf(ShaderParameter("CellSize1","Cell size",1f,0f,2f,0.25f),ShaderParameter("CellSize","Cell size",1f,0f,2f,0.25f)),
            mapOf("scale_type0" to "absolute","scale0" to "2","alias0" to "small","Palette_wrap_mode" to "repeat"),
            listOf(ShaderLookup("Palette","palette.png",false,true,false)))
        val pipeline=ShaderPipeline(targetContext,definition,4,4,4,4){java.io.ByteArrayInputStream(bytes.toByteArray())}
        try {
            for(frame in 0..1) {
                pipeline.render(texture,frame,ShaderState(choice.id,emptyMap()))
                val pixel=ByteBuffer.allocateDirect(4);glReadPixels(2,2,1,1,GL_RGBA,GL_UNSIGNED_BYTE,pixel)
                check(glGetError()==GL_NO_ERROR)
                val expected=intArrayOf(if(frame==0)64 else 96,if(frame==0)0 else 128,255,255)
                repeat(4){val value=pixel.get(it).toInt() and 255;check(kotlin.math.abs(value-expected[it])<=1){"Resource frame $frame channel $it: $value, expected ${expected[it]}"}}
            }
        }finally{pipeline.release()}
    }
    private fun runChecks() {
        try {RetroArchCompiler.compile("#version 450\nvoid main(){ invalid syntax; }",false);error("Invalid shader accepted")}
        catch(expected:IllegalArgumentException){check(!expected.message.isNullOrBlank())}
        for(field in listOf("float values[2];", "struct Item { float gain; };")) {
            val declaration=if(field.startsWith("struct")) "struct Item { float gain; };\nlayout(std140,set=0,binding=0) uniform UBO {Item values[2];} global;"
                else "layout(std140,set=0,binding=0) uniform UBO {$field} global;"
            val value=if(field.startsWith("struct")) "global.values[1].gain" else "global.values[1]"
            try {
                RetroArchCompiler.compile("#version 450\n$declaration\nlayout(location=0) out vec4 color;\nvoid main(){color=vec4($value);}",false)
                error("Unsupported active aggregate accepted")
            }catch(expected:IllegalArgumentException){check(expected.message.orEmpty().contains("Unsupported active uniform array or struct"))}
        }
        val display=eglGetDisplay(EGL_DEFAULT_DISPLAY)
        check(eglInitialize(display,IntArray(2),0,IntArray(2),0))
        val configs=arrayOfNulls<android.opengl.EGLConfig>(1);val count=IntArray(1)
        check(eglChooseConfig(display,intArrayOf(EGL_RENDERABLE_TYPE,0x40,EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_NONE),0,configs,0,1,count,0) && count[0]>0)
        val context=eglCreateContext(display,configs[0],EGL_NO_CONTEXT,intArrayOf(EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE),0)
        val surface=eglCreatePbufferSurface(display,configs[0],intArrayOf(EGL_WIDTH,4,EGL_HEIGHT,4,EGL_NONE),0)
        check(eglMakeCurrent(display,surface,surface,context))
        val texture=IntArray(1);glGenTextures(1,texture,0)
        try {
            glBindTexture(GL_TEXTURE_2D,texture[0]);glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,4,4,0,GL_RGBA,GL_UNSIGNED_BYTE,null)
            val source="""
                #version 450
                layout(std140,set=0,binding=0) uniform UBO {
                    mat4 MVP;
                    vec4 SourceSize;
                    uint FrameCount;
                    vec4 OutputSize;
                    float filter;
                    float unusedWithoutParameter;
                    float unusedArray[2];
                } global;
                layout(push_constant) uniform Push {
                    float sample;
                    vec4 FinalViewportSize;
                    int FrameDirection;
                } params;
                float initialized=
                    global.filter * params.sample;
                #pragma stage vertex
                layout(location=0) in vec4 Position;
                layout(location=0) out vec2 vertexUV;
                #pragma stage fragment
                layout(location=0) in vec2 fragmentUV;
                layout(location=0) out vec4 FragColor;
                const vec3 delta[2][2]={{vec3(0),vec3(1,2,3)},{vec3(1),vec3(0)}};
                #pragma stage vertex
                void main(){gl_Position=global.MVP*Position;vertexUV=Position.xy*0.5+0.5;}
                #pragma stage fragment
                void main(){
                    float phase=mod(global.FrameCount,3.0);
                    FragColor=vec4(initialized.xxx * delta[0][1],1.0);
                    if(abs(fragmentUV.x-0.625)>0.001 || phase!=1.0 || params.FrameDirection<0.5 || global.SourceSize.x!=4.0 ||
                        global.OutputSize.y!=4.0 || params.FinalViewportSize.z!=0.25)
                        FragColor=vec4(0.0);
                }
            """.trimIndent()
            val choice=ShaderChoice("native_test","Native layout test","test.slang")
            val definition=ShaderDefinition(choice,listOf(ShaderPass("test.slang",source)),emptyList(),mapOf("filter" to "0.5","sample" to "0.5"),emptyList())
            val pipeline=ShaderPipeline(targetContext,definition,4,4,4,4)
            try {
                pipeline.render(texture[0],7,ShaderState(choice.id,emptyMap()))
                val pixel=ByteBuffer.allocateDirect(4)
                glReadPixels(2,2,1,1,GL_RGBA,GL_UNSIGNED_BYTE,pixel)
                check(glGetError()==GL_NO_ERROR)
                val expected=intArrayOf(64,128,191,255)
                repeat(4){val value=pixel.get(it).toInt() and 255;check(kotlin.math.abs(value-expected[it])<=1){"Channel $it: $value, expected ${expected[it]}"}}
            }finally{pipeline.release()}
            val collision="""
                #version 450
                #pragma stage vertex
                layout(location=0) in vec4 Position;
                layout(set=0,binding=1) uniform sampler2D filter;
                void main(){gl_Position=Position+texture(filter,vec2(0.5));}
                #pragma stage fragment
                layout(location=0) out vec4 color;
                layout(set=0,binding=2) uniform sampler2D filter_;
                void main(){color=texture(filter_,vec2(0.5));}
            """.trimIndent()
            try {
                ShaderPipeline(targetContext,definition.copy(passes=listOf(ShaderPass("collision.slang",collision))),4,4,4,4).release()
                error("Ambiguous cross-stage sampler names accepted")
            }catch(expected:IllegalStateException){check(expected.message.orEmpty().contains("Ambiguous shader interface name")){expected.stackTraceToString()}}
            checkResourceBindings(texture[0])
            ShaderCatalog.choices.forEach { selected ->
                val shader=ShaderPipeline(targetContext,ShaderCatalog.load(targetContext,selected.id),4,4,4,4)
                try {repeat(3){shader.render(texture[0],it,ShaderState(selected.id,emptyMap()))};glFinish()}
                finally{shader.release()}
            }
        }finally {
            glDeleteTextures(1,texture,0)
            eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT)
            eglDestroySurface(display,surface);eglDestroyContext(display,context);eglTerminate(display)
        }
    }
}
