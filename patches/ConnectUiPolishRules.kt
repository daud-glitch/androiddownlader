package com.ddownloader.app

internal object ConnectUiPolishRules {
    // Always leave roughly a quarter of compact windows exposed, with a tablet cap.
    fun drawerWidth(screenWidthDp:Int):Int =
        (screenWidthDp.coerceAtLeast(1)*0.75f).toInt().coerceIn(1,280)
}
