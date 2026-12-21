package dev.pako.bfi.effects

internal fun needsShaderFrame(fresh:Boolean,changed:Boolean,phase:String,elapsedNanos:Long):Boolean =
    fresh || changed || (phase!="crt" && elapsedNanos>33_000_000)
