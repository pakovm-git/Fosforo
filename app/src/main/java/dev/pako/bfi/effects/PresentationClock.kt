package dev.pako.bfi.effects

import kotlin.math.roundToLong

internal class PresentationClock(private val periodNanos: Double) {
    init { require(periodNanos.isFinite() && periodNanos > 0) }
    private var previousTarget: Long? = null
    private var previousSlot=0L
    fun slot(targetNanos: Long): Long {
        val previous=previousTarget?:return 0L.also{previousTarget=targetNanos}
        // Quantize each gap so a slightly inaccurate reported refresh cannot accumulate phase error.
        val steps=((targetNanos-previous)/periodNanos).roundToLong()
        if(steps>0){previousSlot+=steps;previousTarget=targetNanos}
        return previousSlot
    }
}

internal fun nextOutputPresentation(expected:Long,now:Long,period:Long):Long {
    require(period>0)
    if(expected<=0)return now+period
    return if(expected>now)expected else expected+((now-expected)/period+1)*period
}
