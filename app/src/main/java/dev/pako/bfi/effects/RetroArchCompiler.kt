package dev.pako.bfi.effects

internal data class CompiledShaderStage(val source:String,
    val blockMembers:Map<Pair<String,Int>,String>,val uniformNames:Map<String,String>)

/** Pinned MIT-licensed RetroArch compiler; runs only when constructing a shader program. */
internal object RetroArchCompiler {
    init { System.loadLibrary("fosforo_rslc") }
    fun compile(source:String,vertex:Boolean):CompiledShaderStage {
        val result=compileNative(source,vertex)
        var index=4
        val blockMembers=buildMap {
            repeat(result[2].toInt()) {
                val offset=result[index++].toInt();put(result[1] to offset,result[index++])
            }
        }
        val names=buildList {
            repeat(result[3].toInt()){add("_fosforo_push." to result[index++])}
            while(index<result.size)add("" to result[index++])
        }
        val uniformNames=names.associate{(prefix,name)->prefix+name to name}.toMutableMap()
        // rslc escapes reserved identifiers; exact original names take precedence over aliases.
        names.forEach{(prefix,name)->uniformNames.putIfAbsent(prefix+name+"_",name)}
        return CompiledShaderStage(result[0],blockMembers,uniformNames)
    }
    private external fun compileNative(source:String,vertex:Boolean):Array<String>
}
