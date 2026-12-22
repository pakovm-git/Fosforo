package dev.pako.bfi.state

import org.junit.Assert.*
import org.junit.Test

class BfiRateGateTest {
    @Test fun missedDisplayEventsCannotLeaveBfiPausedIndefinitely() {
        val gate=BfiRateGate()
        var now=0L
        assertFalse(gate.available(60.0,now))
        while(now<7000) {
            val delay=gate.recheckDelay(now)
            assertNotNull("Paused BFI must keep checking for recovery",delay)
            now+=delay!!
            // No display-change notifications: only the scheduled checks run.
            if(gate.available(if(now<1000)60.0 else 120.0,now)) {
                assertEquals(6000L,now)
                return
            }
        }
        fail("BFI never recovered at sustained high refresh")
    }

    @Test fun scheduledChecksCatchALowRateDipDuringRecovery() {
        val gate=BfiRateGate()
        assertFalse(gate.available(60.0,0))
        var now=0L
        while(now<9500) {
            val delay=gate.recheckDelay(now)!!
            assertTrue(delay in 1..250L)
            now+=delay
            val hz=if(now<1000 || now in 4000..4499)60.0 else 120.0
            assertEquals("Recovery at $now",now==9500L,gate.available(hz,now))
        }
        assertNull(gate.recheckDelay(now))
    }

    @Test fun aLongerEntryBurstDoesNotResumeAtTheRecoveryWakeup() {
        val gate=BfiRateGate()
        assertFalse(gate.available(60.0,22))
        assertFalse(gate.available(120.0,84))
        assertFalse(gate.available(120.0,2084))
        assertFalse(gate.available(60.0,2227))
    }

    @Test fun flycastEntryDoesNotResumeBfiDuringShortHighRateBursts() {
        val gate=BfiRateGate()
        assertTrue(gate.available(120.0,0))
        // Physical display transitions captured while returning to the running game.
        for((time,hz) in listOf(16L to 60.0,90L to 120.0,908L to 60.0,965L to 120.0,
            2478L to 60.0,4832L to 120.0,5013L to 60.0,5071L to 120.0,6570L to 60.0))
            assertFalse("BFI resumed at $time ms",gate.available(hz,time))
    }

    @Test fun recoveryRequiresFiveContinuousSecondsFromTheFirstHighObservation() {
        val gate=BfiRateGate()
        assertFalse(gate.available(60.0,0))
        assertFalse(gate.available(120.0,10_000))
        assertFalse(gate.available(120.0,14_999))
        assertTrue(gate.available(120.0,15_000))
        assertTrue(gate.available(120.0,15_001))
        assertFalse(gate.available(60.0,16_000))
        assertFalse(gate.available(120.0,17_000))
        assertFalse(gate.available(60.0,21_999))
        assertFalse(gate.available(120.0,22_000))
        assertTrue(gate.available(120.0,27_000))
    }

    @Test fun pausedBfiKeepsCheckingUntilRecoveryOrReset() {
        val gate=BfiRateGate()
        assertNull(gate.recheckDelay(0))
        assertFalse(gate.available(Double.NaN,0))
        assertEquals(250L,gate.recheckDelay(0))
        assertFalse(gate.available(120.0,500))
        assertEquals(250L,gate.recheckDelay(500))
        assertFalse(gate.available(120.0,600))
        assertEquals(250L,gate.recheckDelay(600))
        assertFalse(gate.available(Double.POSITIVE_INFINITY,700))
        assertEquals(250L,gate.recheckDelay(700))
        assertFalse(gate.available(100.0,800))
        assertEquals(1L,gate.recheckDelay(5799))
        assertEquals(0L,gate.recheckDelay(5800))
        assertTrue(gate.available(100.0,5800))
        assertNull(gate.recheckDelay(5800))
        assertFalse(gate.available(99.9,6000))
        gate.reset()
        assertNull(gate.recheckDelay(6001))
        assertTrue(gate.available(120.0,6001))
    }
}
