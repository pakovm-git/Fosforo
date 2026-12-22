package dev.pako.bfi.state

private const val BFI_RECOVERY_MILLIS=5000L

/** Shared eligibility for the controller and blackout output. */
internal class BfiRateGate {
    private var paused=false
    private var highSince:Long?=null
    fun available(hz:Double,now:Long):Boolean {
        if(!hz.isFinite() || hz<100.0){paused=true;highSince=null;return false}
        if(!paused)return true
        val since=highSince?:now.also{highSince=it}
        // App entry can briefly restore 120 Hz before the game forces 60 Hz again.
        if(now-since<BFI_RECOVERY_MILLIS)return false
        paused=false;highSince=null
        return true
    }
    fun recheckDelay(now:Long):Long?=if(paused)
        highSince?.let{(BFI_RECOVERY_MILLIS-(now-it)).coerceIn(0,250L)}?:250L else null
    fun reset(){paused=false;highSince=null}
}
