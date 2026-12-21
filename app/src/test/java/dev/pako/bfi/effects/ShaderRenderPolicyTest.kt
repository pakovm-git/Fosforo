package dev.pako.bfi.effects

import org.junit.Assert.*
import org.junit.Test

class ShaderRenderPolicyTest {
    @Test fun staticLiveCaptureRetainsTheProcessedFrame() {
        assertFalse(needsShaderFrame(false,false,"crt",60_000_000_000))
    }
    @Test fun liveCaptureRendersNewPixelsAndParameterChanges() {
        assertTrue(needsShaderFrame(true,false,"crt",0))
        assertTrue(needsShaderFrame(false,true,"crt",0))
    }
    @Test fun syntheticAndLegacyShaderAnimationKeepTheirTimer() {
        assertTrue(needsShaderFrame(false,false,"shader",33_000_001))
        assertFalse(needsShaderFrame(false,false,"shader",33_000_000))
    }
}
