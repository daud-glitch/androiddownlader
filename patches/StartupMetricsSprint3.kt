package com.ddownloader.app

import android.app.Activity
import android.os.SystemClock
import android.view.ViewTreeObserver
import kotlinx.coroutines.flow.MutableStateFlow

internal object StartupMetricsSprint3 {
    val firstDrawMs=MutableStateFlow<Long?>(null)
    private var generation=0L
    /** Starts at Activity.onCreate, not process start. Record only the first activity content draw. */
    fun observe(activity:Activity,started:Long){
        val token=++generation
        firstDrawMs.value=null
        val view=activity.window.decorView
        var captured=false
        val listener=object:ViewTreeObserver.OnDrawListener{
            override fun onDraw(){
                if(captured)return
                captured=true
                val duration=PerformanceRulesSprint3.elapsed(started,SystemClock.elapsedRealtime())
                view.post{
                    if(view.viewTreeObserver.isAlive)view.viewTreeObserver.removeOnDrawListener(this)
                    if(token==generation&&!activity.isDestroyed){
                        firstDrawMs.value=duration
                        activity.reportFullyDrawn()
                    }
                }
            }
        }
        view.viewTreeObserver.addOnDrawListener(listener)
    }
}
