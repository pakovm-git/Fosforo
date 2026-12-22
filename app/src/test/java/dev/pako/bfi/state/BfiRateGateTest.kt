package dev.pako.bfi.state

import org.junit.Assert.*
import org.junit.Test

class BfiRateGateTest {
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

    @Test fun onlyPendingHighRateRecoveryNeedsAWakeup() {
        val gate=BfiRateGate()
        assertNull(gate.recheckDelay(0))
        assertFalse(gate.available(Double.NaN,0))
        assertNull(gate.recheckDelay(0))
        assertFalse(gate.available(120.0,500))
        assertEquals(5000L,gate.recheckDelay(500))
        assertFalse(gate.available(120.0,600))
        assertEquals(4900L,gate.recheckDelay(600))
        assertFalse(gate.available(Double.POSITIVE_INFINITY,700))
        assertNull(gate.recheckDelay(700))
        assertFalse(gate.available(100.0,800))
        assertEquals(0L,gate.recheckDelay(5800))
        assertTrue(gate.available(100.0,5800))
        assertNull(gate.recheckDelay(5800))
        assertFalse(gate.available(99.9,6000))
        gate.reset()
        assertNull(gate.recheckDelay(6001))
        assertTrue(gate.available(120.0,6001))
    }
}
