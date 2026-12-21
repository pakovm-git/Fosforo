package dev.pako.bfi.effects

import org.junit.Assert.*
import org.junit.Test

class RenderRequestsTest {
    private fun frame(number:Long)=RenderRequest(number,number+10,number+20,number+30)
    @Test fun queuedDrawUsesNewestFrameAndPresentationTime() {
        val requests=RenderRequests()
        assertTrue(requests.offer(frame(1)))
        assertFalse(requests.offer(frame(2)))
        assertFalse(requests.offer(frame(3)))
        assertEquals(frame(3),requests.take())
        assertNull(requests.take())
    }
    @Test fun arrivalsDuringADrawQueueOnlyOneFollowingDraw() {
        val requests=RenderRequests()
        assertTrue(requests.offer(frame(1)))
        assertEquals(frame(1),requests.take())
        assertTrue(requests.offer(frame(2)))
        assertFalse(requests.offer(frame(3)))
        assertEquals(frame(3),requests.take())
        assertTrue(requests.offer(frame(4)))
    }
}
