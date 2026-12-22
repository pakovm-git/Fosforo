package dev.pako.bfi.effects

import android.opengl.GLES30.*
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Uses the linked GLES program's layout, including std140 padding and matrix strides. */
internal class ShaderUniforms(program:Int,stages:List<CompiledShaderStage>) {
    private data class Block(val id:Int,val data:ByteBuffer)
    private val blocks=mutableListOf<Block>()
    private val blockMembers=stages.flatMap{it.blockMembers.entries}.associate{it.toPair()}
    private val uniformNames=stages.flatMap{it.uniformNames.entries}.groupBy({it.key},{it.value})
    val values:List<ShaderUniform>
    init {
        fun property(key:Int):Int=IntArray(1).also{glGetProgramiv(program,key,it,0)}[0]
        try {
            val count=property(GL_ACTIVE_UNIFORM_BLOCKS)
            val limit=IntArray(1);glGetIntegerv(GL_MAX_UNIFORM_BUFFER_BINDINGS,limit,0)
            require(count<=limit[0]){"Too many shader uniform blocks"}
            repeat(count) { index ->
                val size=IntArray(1);glGetActiveUniformBlockiv(program,index,GL_UNIFORM_BLOCK_DATA_SIZE,size,0)
                require(size[0] in 1..65536){"Shader uniform block exceeds 64 KiB"}
                val id=IntArray(1);glGenBuffers(1,id,0)
                val block=Block(id[0],ByteBuffer.allocateDirect(size[0]).order(ByteOrder.nativeOrder()))
                blocks+=block
                glBindBuffer(GL_UNIFORM_BUFFER,block.id);glBufferData(GL_UNIFORM_BUFFER,size[0],null,GL_DYNAMIC_DRAW)
                glUniformBlockBinding(program,index,index)
            }
            values=(0 until property(GL_ACTIVE_UNIFORMS)).mapNotNull { index ->
                val size=IntArray(1);val type=IntArray(1)
                val name=glGetActiveUniform(program,index,size,0,type,0)
                fun layout(key:Int):Int=IntArray(1).also{glGetActiveUniformsiv(program,1,intArrayOf(index),0,key,it,0)}[0]
                val block=layout(GL_UNIFORM_BLOCK_INDEX)
                val offset=if(block<0)0 else layout(GL_UNIFORM_OFFSET)
                val semantic=if(block>=0 && stages.isNotEmpty()) {
                    blockMembers[glGetActiveUniformBlockName(program,block) to offset]?:return@mapNotNull null
                }else {
                    val originals=uniformNames[name].orEmpty().distinct()
                    // shortcut: reject ambiguous cross-stage escapes; expose exact emitted names if needed.
                    check(originals.size<=1){"Ambiguous shader interface name: $name"}
                    originals.firstOrNull()?:name
                }
                check(size[0]==1 && !name.endsWith("[0]")){"Uniform arrays are not supported: $name"}
                val location=glGetUniformLocation(program,name)
                if(block<0 && location<0)null else ShaderUniform(semantic,type[0],location,
                    if(block<0)null else blocks[block].data,
                    offset,
                    if(block<0)0 else layout(GL_UNIFORM_MATRIX_STRIDE))
            }
        }catch(error:Exception){release();throw error}
    }
    fun upload() {
        blocks.forEachIndexed { index,block ->
            block.data.position(0)
            glBindBuffer(GL_UNIFORM_BUFFER,block.id)
            glBufferSubData(GL_UNIFORM_BUFFER,0,block.data.capacity(),block.data)
            glBindBufferBase(GL_UNIFORM_BUFFER,index,block.id)
        }
    }
    fun release(){blocks.forEach{glDeleteBuffers(1,intArrayOf(it.id),0)};blocks.clear()}
}

internal class ShaderUniform(val name:String,val type:Int,private val location:Int,
                             private val data:ByteBuffer?,private val offset:Int,private val matrixStride:Int) {
    val sizeInput=if(type==GL_FLOAT_VEC2 || type==GL_FLOAT_VEC4)
        shaderSizeInput(name.substringAfterLast('.')) else null
    fun setInt(value:Int) {
        check(type==GL_INT || type==GL_UNSIGNED_INT || type==GL_BOOL || type==GL_FLOAT || type==GL_SAMPLER_2D){"Invalid integer uniform $name"}
        if(type==GL_FLOAT){setFloat(value.toFloat());return}
        if(data!=null)data.putInt(offset,value)
        else if(type==GL_UNSIGNED_INT)glUniform1ui(location,value) else glUniform1i(location,value)
    }
    fun setFloat(value:Float) {
        check(type==GL_FLOAT){"Invalid float uniform $name"}
        if(data!=null)data.putFloat(offset,value) else glUniform1f(location,value)
    }
    fun setSize(w:Int,h:Int) {
        check(type==GL_FLOAT_VEC2 || type==GL_FLOAT_VEC4){"Invalid size uniform $name"}
        if(data!=null) {
            data.putFloat(offset,w.toFloat());data.putFloat(offset+4,h.toFloat())
            if(type==GL_FLOAT_VEC4){data.putFloat(offset+8,1f/w);data.putFloat(offset+12,1f/h)}
        } else if(type==GL_FLOAT_VEC4)glUniform4f(location,w.toFloat(),h.toFloat(),1f/w,1f/h)
        else glUniform2f(location,w.toFloat(),h.toFloat())
    }
    fun setIdentity() {
        check(type==GL_FLOAT_MAT4){"Invalid matrix uniform $name"}
        if(data!=null)for(column in 0..3)for(row in 0..3)
            data.putFloat(offset+column*matrixStride+row*4,if(column==row)1f else 0f)
        else glUniformMatrix4fv(location,1,false,IDENTITY,0)
    }
    companion object {
        private val IDENTITY=floatArrayOf(1f,0f,0f,0f,0f,1f,0f,0f,0f,0f,1f,0f,0f,0f,0f,1f)
    }
}
