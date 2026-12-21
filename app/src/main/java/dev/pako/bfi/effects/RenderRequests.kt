package dev.pako.bfi.effects

import java.util.concurrent.atomic.AtomicReference

internal data class RenderRequest(val frame:Long,val presentation:Long,val slot:Long,val requestedAt:Long)

/** One queued draw; taking a request allows the next draw to queue while rendering. */
internal class RenderRequests {
    private val pending=AtomicReference<RenderRequest?>(null)
    fun offer(request:RenderRequest):Boolean = pending.getAndSet(request)==null
    fun take():RenderRequest? = pending.getAndSet(null)
}
