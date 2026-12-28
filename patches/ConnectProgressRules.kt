package com.ddownloader.app

internal object ConnectProgressRules {
    // Keep control traffic off the payload path and bound update cadence.
    fun shouldReport(lastNanos:Long?,nowNanos:Long,finalSample:Boolean):Boolean =
        finalSample || lastNanos==null || nowNanos-lastNanos>=1_000_000_000L
}
