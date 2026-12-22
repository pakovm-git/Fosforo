package dev.pako.bfi.effects

/** Includes are expanded by ShaderCatalog; Slang language handling belongs to rslc. */
object ShaderSource {
    fun prepare(source:String,vertex:Boolean,slang:Boolean):String {
        require(!Regex("(?m)^[ \t]*#include\\b").containsMatchIn(withoutComments(source))) {
            "Expand shader includes before compiling the source"
        }
        if (!slang) {
            val body=source.replace(Regex("(?m)^[ \t]*#(?:version|pragma)\\b[^\\r\\n]*"), "")
            return "#version 310 es\nprecision highp float;\nprecision highp int;\n" +
                "#define ${if(vertex) "VERTEX" else "FRAGMENT"}\n#define PARAMETER_UNIFORM\n$body"
        }
        val masked=withoutComments(source)
        val stages=Regex("(?m)^[ \t]*#pragma[ \t]+stage[ \t]+([^\\r\\n]+)").findAll(masked).toList()
        require(stages.all{it.groupValues[1].trim() in listOf("vertex","fragment")}) {"Unsupported Slang stage"}
        require(stages.map{it.groupValues[1].trim()}.toSet()==setOf("vertex","fragment")) {
            "Slang source requires a vertex and a fragment stage"
        }
        val requested=if(vertex) "vertex" else "fragment"
        val result=source.toCharArray()
        fun blank(start:Int,end:Int) {
            for(i in start until end) if(result[i]!='\n' && result[i]!='\r') result[i]=' '
        }
        stages.forEachIndexed { index,stage ->
            blank(stage.range.first,stage.range.last+1)
            if(stage.groupValues[1].trim()!=requested)
                blank(stage.range.last+1,stages.getOrNull(index+1)?.range?.first?:source.length)
        }
        return String(result)
    }

    private fun withoutComments(source:String):String =
        source.replace(Regex("/\\*[\\s\\S]*?\\*/|//[^\\r\\n]*")) { match ->
            match.value.map{if(it=='\n' || it=='\r') it else ' '}.joinToString("")
        }
}
