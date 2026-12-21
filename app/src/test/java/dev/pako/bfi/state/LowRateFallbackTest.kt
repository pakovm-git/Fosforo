package dev.pako.bfi.state

import dev.pako.bfi.model.*
import dev.pako.bfi.rules.AppRuleResolver
import org.junit.Assert.*
import org.junit.Test

class LowRateFallbackTest {
    @Test fun aLowRateStartCanCreateTheWindowNeededToRequestHighRefresh() {
        val settings=BfiSettings(requestRefresh=true,refreshTarget=RefreshTarget.Numeric(120.0))
        val controller=BfiController()
        controller.start(settings,SessionMode.Timed(30),0)
        val epoch=controller.state.epoch
        val output=AppRuleResolver.resolveOutput(settings,"game",false,false,true,bfiAvailable=false)
        assertTrue(controller.reconcile(true,null,output.pattern,output.reason).isEmpty())
        assertEquals(Phase.STARTING,controller.state.phase)
        assertEquals(settings.globalPattern,output.pattern)
        controller.firstFrame(epoch)
        assertEquals(Phase.RUNNING,controller.state.phase)
        assertEquals(30_000L,controller.state.deadlineUptimeMillis)
        assertTrue(controller.stop().contains(Effect.RemoveRender))
        assertFalse(controller.accepts(epoch))
    }
    @Test fun combinedOutputKeepsItsCaptureEpochAndSavedSettingsAtLowRate() {
        val settings=BfiSettings(crtEnabled=true)
        val controller=BfiController()
        controller.start(settings,SessionMode.Timed(30),0)
        val epoch=controller.state.epoch
        controller.firstFrame(epoch)
        val output=AppRuleResolver.resolveOutput(settings,"game",false,false,true,bfiAvailable=false)
        val effects=controller.reconcile(true,null,output.pattern,output.reason)
        assertTrue(effects.isEmpty())
        assertEquals(epoch,controller.state.epoch)
        assertEquals(Phase.RUNNING,controller.state.phase)
        assertEquals(settings,controller.state.settings)
        assertEquals(30_000L,controller.state.deadlineUptimeMillis)
    }
    @Test fun bfiOnlyPausesAtLowRateAndResumesWithoutExtendingItsDeadline() {
        val settings=BfiSettings()
        val controller=BfiController()
        controller.start(settings,SessionMode.Timed(30),0)
        val epoch=controller.state.epoch
        controller.firstFrame(epoch)
        val output=AppRuleResolver.resolveOutput(settings,"game",false,false,true,bfiAvailable=false)
        assertEquals(listOf(Effect.RemoveRender),controller.reconcile(true,null,output.pattern,output.reason))
        assertEquals(Phase.SUSPENDED,controller.state.phase)
        assertEquals(Reason.LOW_RATE,controller.state.reason)
        assertTrue(controller.state.userEnabled)
        assertFalse(controller.accepts(epoch))
        val restored=AppRuleResolver.resolveOutput(settings,"game",false,false,true,bfiAvailable=true)
        assertTrue(controller.reconcile(true,null,restored.pattern,restored.reason).any{it is Effect.Render})
        assertEquals(settings,controller.state.settings)
        assertEquals(30_000L,controller.state.deadlineUptimeMillis)
    }
    @Test fun anUnavailablePostLockShaderDoesNotKeepEmptyOutputRunning() {
        val output=AppRuleResolver.resolveOutput(BfiSettings(crtEnabled=true),"game",false,false,true,
            bfiAvailable=false,crtAvailable=false)
        assertNull(output.pattern)
        assertEquals(Reason.LOW_RATE,output.reason)
    }
    @Test fun aRateFallbackCannotBypassAnAppExclusion() {
        val output=AppRuleResolver.resolveOutput(BfiSettings(crtEnabled=true,excludedPackages=setOf("game")),
            "game",false,false,true,bfiAvailable=false)
        assertNull(output.pattern)
        assertEquals(Reason.EXCLUDED,output.reason)
    }
}
