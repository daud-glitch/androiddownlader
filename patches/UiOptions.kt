package com.ddownloader.app
import android.content.Context
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.MutableStateFlow

internal data class UiOptions(val drawerGestures:Boolean,val drawerFilters:Boolean,val drawerBatch:Boolean,val searchAction:Boolean,val browserAction:Boolean,val bottomNav:Boolean,val bottomBrowser:Boolean,val bottomFiles:Boolean,val addFab:Boolean)
internal object UiPrefs{
    val version=MutableStateFlow(0)
    fun read(c:Context):UiOptions{
        fun b(k:String,d:Boolean=true)=ExtraPrefs.bool(c,"ui_"+k,d)
        return UiOptions(b("drawer_gestures"),b("drawer_filters"),b("drawer_batch"),b("search"),b("browser"),b("bottom",false),b("bottom_browser"),b("bottom_files"),b("fab"))
    }
}
@Composable internal fun UiOptionsPanel(){
    val c=LocalContext.current
    Text("Navigation and toolbar",style=MaterialTheme.typography.titleMedium)
    listOf(
        Triple("Swipe to open drawer","drawer_gestures",true),
        Triple("Show download filters in drawer","drawer_filters",true),
        Triple("Show batch downloads in drawer","drawer_batch",true),
        Triple("Show search in toolbar","search",true),
        Triple("Show browser shortcut in toolbar","browser",true),
        Triple("Show bottom navigation","bottom",false),
        Triple("Browser tab in bottom navigation","bottom_browser",true),
        Triple("Files tab in bottom navigation","bottom_files",true),
        Triple("Show floating add button","fab",true)
    ).forEach{(label,k,d)->
        var v by remember(k){mutableStateOf(ExtraPrefs.bool(c,"ui_"+k,d))}
        androidx.compose.foundation.layout.Row{
            androidx.compose.material3.Text(label,androidx.compose.ui.Modifier.weight(1f))
            Switch(v,{v=it;ExtraPrefs.put(c,"ui_"+k,it);UiPrefs.version.value++})
        }
    }
    ExtraToggle("Animate progress rings","ui_animation",true)
    Text("Downloads and Settings remain available in bottom navigation. Add URL remains in the main menu.",style=MaterialTheme.typography.bodySmall)
}
