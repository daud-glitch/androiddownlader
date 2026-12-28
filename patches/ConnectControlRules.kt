package com.ddownloader.app
internal object ConnectControlRules {
    fun mayResume(seenPaused:Boolean,currentlyPaused:Boolean,stillQueued:Boolean,working:Boolean):Boolean =
        seenPaused && !currentlyPaused && stillQueued && !working
}
