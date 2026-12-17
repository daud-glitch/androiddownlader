package com.ddownloader.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal object BrandColors {
    fun valid(hex:String)=hex.matches(Regex("#[0-9a-fA-F]{6}"))
    fun parse(hex:String):Color?=if(valid(hex))Color(android.graphics.Color.parseColor(hex))else null
    fun foreground(color:Color):Color=if(color.luminance()>0.179f)Color.Black else Color.White
}
@Composable internal fun FinalAppearancePanel(){
    val c=LocalContext.current
    val appearance by AppearancePrefs.state.collectAsState()
    var hex by remember{mutableStateOf(if(BrandColors.valid(appearance.accent))appearance.accent else "#1765D6")}
    Text("Custom accent (HEX)",style=MaterialTheme.typography.titleMedium)
    OutlinedTextField(hex,{hex=it.take(7)},label={Text("#RRGGBB")},singleLine=true,isError=!BrandColors.valid(hex),modifier=Modifier.fillMaxWidth())
    BrandColors.parse(hex)?.let{color->Box(Modifier.fillMaxWidth().background(color,RoundedCornerShape(12.dp)).padding(16.dp)){Text("Accent preview",color=BrandColors.foreground(color))}}
    TextButton(enabled=BrandColors.valid(hex),onClick={AppearancePrefs.save(c,appearance.copy(accent=hex.uppercase(java.util.Locale.ROOT)))}){Text("Apply custom accent")}
    Text("Navigation and layout",style=MaterialTheme.typography.titleMedium)
    // Keep the same keys as UiOptionsPanel so Appearance and Navigation cannot disagree.
    ExtraToggle("Show bottom navigation","ui_bottom",true)
    ExtraToggle("Show dashboard in Go to menu","ui_dashboard",true)
    ExtraToggle("Show browser shortcut in toolbar","ui_browser",true)
    ExtraToggle("Show add-download floating button","ui_fab",true)
    ExtraToggle("Show drawer download filters","ui_drawer_filters",true)
    ExtraToggle("Animate progress rings","ui_animation",true)
    ExtraToggle("Show circular download progress","ui_ring",true)
    ExtraToggle("Show download integrity hashes","ui_hash",true)
    ExtraToggle("Use wider content on tablets","ui_wide",false)
    ExtraToggle("Navigation haptic feedback","ui_haptic",true)
    Text("Uses the same navigation keys as Settings → Navigation. Drawer keeps filters and Remote Connect.",style=MaterialTheme.typography.bodySmall)
}
