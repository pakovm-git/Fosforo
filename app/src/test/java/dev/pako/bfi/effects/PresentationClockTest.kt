package dev.pako.bfi.effects

import org.junit.Assert.*
import org.junit.Test

class PresentationClockTest {
    @Test fun firstPresentationAnchorsPhaseAndJitterDoesNotDuplicateSlots() {
        val clock = PresentationClock(100.0)
        assertEquals(0L, clock.slot(10_050))
        assertEquals(1L, clock.slot(10_149))
        assertEquals(2L, clock.slot(10_251))
        assertEquals(3L, clock.slot(10_350))
    }
    @Test fun missedCallbacksAdvanceByPresentationTime() {
        val clock = PresentationClock(100.0)
        clock.slot(1000)
        assertEquals(4L, clock.slot(1400))
        assertTrue(BfiPattern.parse("1,1,2,1")!!.blackAt(clock.slot(1400)))
    }
    @Test fun slightlyDifferentActualRefreshDoesNotAccumulateAPhaseSlip() {
        val clock=PresentationClock(8_333_333.0)
        repeat(1200) { frame ->
            assertEquals(frame.toLong(),clock.slot(1_000_000_000L+frame*8_341_667L))
        }
    }
    @Test fun duplicateOrBackwardTargetsDoNotShiftTheNextSlot() {
        val clock=PresentationClock(100.0)
        assertEquals(0L,clock.slot(1000))
        assertEquals(1L,clock.slot(1100))
        assertEquals(1L,clock.slot(1100))
        assertEquals(1L,clock.slot(1000))
        assertEquals(2L,clock.slot(1200))
        assertEquals(5L,clock.slot(1500))
    }
    @Test fun periodMustBeFiniteAndPositive() {
        listOf(0.0,-1.0,Double.NaN,Double.POSITIVE_INFINITY).forEach {
            assertThrows(IllegalArgumentException::class.java) { PresentationClock(it) }
        }
    }
    @Test fun outputKeepsAnUpcomingDisplayTime() {
        assertEquals(1100L,nextOutputPresentation(1100,1050,100))
    }
    @Test fun outputAdvancesExpiredDisplayTimesByWholePeriods() {
        assertEquals(1100L,nextOutputPresentation(1000,1000,100))
        assertEquals(1400L,nextOutputPresentation(1000,1350,100))
    }
    @Test fun outputWithoutADisplayCallbackUsesOnePeriodAhead() {
        assertEquals(1150L,nextOutputPresentation(0,1050,100))
    }
    @Test fun outputRejectsAnInvalidPeriod() {
        assertThrows(IllegalArgumentException::class.java){nextOutputPresentation(1000,1050,0)}
        assertThrows(IllegalArgumentException::class.java){nextOutputPresentation(1000,1050,-1)}
    }
}
