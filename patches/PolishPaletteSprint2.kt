package com.ddownloader.app

/** Semantic icon accents, not status-only indicators. Text remains readable independently. */
internal object PolishPaletteSprint2 {
    data class Tone(val light:Long,val dark:Long)
    private val blue=Tone(0xFF1554B2,0xFF9DC9FF)
    private val teal=Tone(0xFF08776B,0xFF80D8C7)
    private val amber=Tone(0xFF8A5000,0xFFFFC77A)
    private val violet=Tone(0xFF6742B4,0xFFCBB8FF)
    private val rose=Tone(0xFFA52B60,0xFFFFA9CF)
    private val green=Tone(0xFF1B7049,0xFF93D9AC)
    private val slate=Tone(0xFF46586A,0xFFC4D3E3)
    fun color(key:String,dark:Boolean):Long {
        val tone=when(key.lowercase(java.util.Locale.ROOT)){
            "downloads","download-tuning","performance","home","video"->blue
            "browser","browser-advanced","images","network-budget"->teal
            "files","storage","archives","scheduler"->amber
            "connect","appearance","style","documents","navigation"->violet
            "notifications","audio","player","media"->rose
            "privacy","apps"->green
            else->slate
        }
        return if(dark)tone.dark else tone.light
    }
    private fun luminance(rgb:Long):Double {
        fun channel(shift:Int):Double{
            val x=((rgb shr shift) and 255).toDouble()/255
            return if(x<=0.04045)x/12.92 else Math.pow((x+0.055)/1.055,2.4)
        }
        return .2126*channel(16)+.7152*channel(8)+.0722*channel(0)
    }
    fun contrast(a:Long,b:Long):Double {
        val x=luminance(a);val y=luminance(b)
        return (maxOf(x,y)+.05)/(minOf(x,y)+.05)
    }
}
