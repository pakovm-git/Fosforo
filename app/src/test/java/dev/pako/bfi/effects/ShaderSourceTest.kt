package dev.pako.bfi.effects

import org.junit.Assert.*
import org.junit.Test

class ShaderSourceTest {
    @Test fun repeatedStageSectionsPreserveNativeBlockLayoutsAndLineNumbers() {
        val source = """
            #version 450
            layout(push_constant) uniform Push { uint FrameCount; } params;
            /* #pragma stage compute */
            #pragma stage vertex
            layout(location=0) in vec4 Position;
            #pragma stage fragment
            layout(location=0) out vec4 FragColor;
            #pragma stage vertex
            void main(){gl_Position=Position;}
            #pragma stage fragment
            void main(){FragColor=vec4(mod(params.FrameCount, 3.0));}
        """.trimIndent()
        val result=ShaderSource.prepare(source,false,true)
        assertTrue(result.contains("layout(push_constant)"))
        assertTrue(result.contains("mod(params.FrameCount, 3.0)"))
        assertFalse(result.contains("in vec4 Position"))
        assertEquals(source.count{it=='\n'},result.count{it=='\n'})
    }
    @Test fun combinedGlslUsesItsOwnStageGuardsAndParameterUniforms() {
        val source = """
            #version 130
            #pragma parameter MASK_DARK "Mask" 0.25 0.0 1.0 0.05
            #if defined(VERTEX)
            void main() { gl_Position = vec4(1.0); }
            #elif defined(FRAGMENT)
            precision mediump float;
            #ifdef PARAMETER_UNIFORM
            uniform float MASK_DARK;
            #endif
            out vec4 FragColor;
            void main() { FragColor = vec4(MASK_DARK); }
            #endif
        """.trimIndent()
        val vertex = ShaderSource.prepare(source, vertex = true, slang = false)
        val fragment = ShaderSource.prepare(source, vertex = false, slang = false)
        assertTrue(vertex.startsWith("#version 310 es\n"))
        assertTrue(vertex.contains("#define VERTEX\n"))
        assertFalse(vertex.contains("#define FRAGMENT\n"))
        assertTrue(fragment.contains("#define FRAGMENT\n"))
        assertTrue(fragment.contains("#define PARAMETER_UNIFORM\n"))
        assertTrue(fragment.contains("precision highp int;"))
        assertTrue(fragment.contains("precision mediump float;"))
        assertFalse(fragment.contains("#pragma"))
        assertEquals(1, Regex("#version").findAll(fragment).count())
    }


    @Test fun nativeSourceKeepsUniformArraysLayoutsAndNumericExpressions() {
        val source="""
            #version 450
            layout(std140,set=0,binding=0) uniform UBO { float weights[2]; } global;
            layout(push_constant) uniform Push { uint FrameCount; } params;
            #pragma stage vertex
            void main(){gl_Position=vec4(0.);}
            #pragma stage fragment
            void main(){float phase=mod(params.FrameCount+1, 3.0);}
        """.trimIndent()
        val result=ShaderSource.prepare(source,false,true)
        assertTrue(result.contains("#version 450"))
        assertTrue(result.contains("layout(std140,set=0,binding=0)"))
        assertTrue(result.contains("float weights[2]"))
        assertTrue(result.contains("mod(params.FrameCount+1, 3.0)"))
        assertFalse(result.contains("gl_Position"))
    }

    @Test fun missingStagesComputeAndUnexpandedIncludesFailClearly() {
        val stages="#pragma stage vertex\nvoid main(){}\n#pragma stage fragment\nvoid main(){}"
        for(source in listOf(stages.replace("#pragma stage fragment",""),
            stages.replace("stage fragment","stage compute"), "#include \"missing.inc\"\n$stages")) {
            assertThrows(IllegalArgumentException::class.java){ShaderSource.prepare(source,false,true)}
        }
    }

    @Test fun reversedStagesAndCommentsKeepOnlyTheRequestedMain() {
        val source="""
            /* #pragma stage compute
               #include "unused.inc" */
            #pragma stage fragment
            void main(){float fragmentOnly=0.;}
            #pragma stage vertex
            void main(){float vertexOnly=0.;}
        """.trimIndent()
        val result=ShaderSource.prepare(source,false,true)
        assertTrue(result.contains("fragmentOnly"));assertFalse(result.contains("vertexOnly"))
    }
}
