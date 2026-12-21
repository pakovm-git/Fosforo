package dev.pako.bfi.effects

import org.junit.Assert.*
import org.junit.Test

class RenderCadenceTest {
    @Test fun blackoutTransactionsAreDistinctFromStaticWindowDraws() {
        val trace=RenderCadence()
        trace.blackout(100,true)
        assertFalse(trace.stop().contains("bfi,"))
        trace.start()
        trace.blackout(200,false)
        trace.nativeDraw(0,true)
        val rows=trace.stop().lineSequence().toList()
        assertTrue(rows.any{it.startsWith("bfi,200,200,0,") && it.endsWith(",0,false,200")})
        assertTrue(rows.any{it.startsWith("native,0,0,0,") && it.endsWith(",0,true,0")})
    }
    @Test fun optInTraceIsBoundedAndStopsRecording() {
        val trace=RenderCadence()
        trace.nativeDraw(1,true)
        assertFalse(trace.stop().contains("native,"))
        trace.start();trace.dropped()
        repeat(5000){trace.nativeDraw(it.toLong(),it%2==1)}
        val report=trace.stop()
        assertTrue(report.startsWith("# coalesced=1"))
        assertEquals(4096,report.lineSequence().count{it.startsWith("native,")})
        trace.record(1,2,3,4,5,true)
        assertEquals(report,trace.stop())
    }
}
