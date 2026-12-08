package com.ddownloader.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

internal data class Style019(val radius:Int=14,val density:Int=1,val monochrome:Boolean=false,val font:Int=0,val status:Int=0,val oneHand:Boolean=false,val preset:Int=0)
internal object StyleRules019{
    fun radius(v:Int)=v.coerceIn(4,24)
    fun density(v:Int)=v.coerceIn(0,2)
    fun padding(v:Int)=listOf(8,12,16)[density(v)]
    fun valid(key:String,value:Any):Boolean=when(key){
        "style_radius"->value is Int&&value in 4..24
        "style_density","style_font","style_status"->value is Int&&value in 0..2
        "style_preset"->value is Int&&value in 0..3
        "style_mono","style_one_hand"->value is Boolean
        "dashboard_layout"->value is Int&&value in 0..2
        else->false
    }
}
internal object StylePrefs019{
    val defaults=Style019()
    fun read(c:Context)=Style019(ExtraPrefs.int(c,"style_radius",14,4,24),ExtraPrefs.int(c,"style_density",1,0,2),ExtraPrefs.bool(c,"style_mono",false),ExtraPrefs.int(c,"style_font",0,0,2),ExtraPrefs.int(c,"style_status",0,0,2),ExtraPrefs.bool(c,"style_one_hand",false),ExtraPrefs.int(c,"style_preset",0,0,3))
    fun set(c:Context,key:String,value:Int){require(StyleRules019.valid(key,value));ExtraPrefs.put(c,key,value);UiPrefs.version.value++}
    fun set(c:Context,key:String,value:Boolean){require(StyleRules019.valid(key,value));ExtraPrefs.put(c,key,value);UiPrefs.version.value++}
    fun reset(c:Context){
        val keys=listOf("style_radius","style_density","style_mono","style_font","style_status","style_one_hand","style_preset","dashboard_graph","dashboard_layout","ui_drawer_gestures","ui_drawer_filters","ui_drawer_batch","ui_search","ui_browser","ui_bottom","ui_bottom_browser","ui_bottom_files","ui_fab","ui_animation")
        val editor=c.getSharedPreferences("extra_settings",Context.MODE_PRIVATE).edit()
        keys.forEach{editor.remove(it)};editor.apply()
        AppearancePrefs.save(c,AppearanceOptions())
        DashboardPrefs.revision.value++;UiPrefs.version.value++
    }
}
internal val LocalStyle019=staticCompositionLocalOf{Style019()}
@Composable internal fun CardShape019()=RoundedCornerShape(LocalStyle019.current.radius.dp)
@Composable internal fun CardPadding019()=StyleRules019.padding(LocalStyle019.current.density).dp
@Composable internal fun StatusColor019(state:String):Color{
    val scheme=MaterialTheme.colorScheme
    val style=LocalStyle019.current
    if(state=="Failed")return scheme.error
    return when(style.status){
        1->scheme.primary
        2->when(state){"Completed"->Color(0xFF0D9488);"Paused","Queued"->Color(0xFF7C3AED);else->Color(0xFF2563EB)}
        else->when(state){"Completed"->Color(0xFF059669);"Paused","Queued"->Color(0xFFB45309);else->scheme.primary}
    }
}
internal fun styleFont019(index:Int):FontFamily=when(index){1->FontFamily.Serif;2->FontFamily.Monospace;else->FontFamily.SansSerif}
@Composable internal fun AdvancedStylePanel019(onTheme:(String)->Unit){
    val c=LocalContext.current
    val revision by UiPrefs.version.collectAsState()
    val style=remember(revision){StylePrefs019.read(c)}
    val appearance by AppearancePrefs.state.collectAsState()
    var reset by remember{mutableStateOf(false)}
    Text("Theme presets",style=MaterialTheme.typography.titleMedium)
    val presets=listOf("Classic blue","Ocean teal","Royal violet","AMOLED minimal")
    SettingChoice("Preset",presets[style.preset],presets){selected->
        val index=presets.indexOf(selected)
        StylePrefs019.set(c,"style_preset",index)
        StylePrefs019.set(c,"style_radius",if(index==3)10 else 14)
        StylePrefs019.set(c,"style_mono",index==3)
        AppearancePrefs.save(c,appearance.copy(accent=listOf("Blue","Teal","Purple","Default")[index]))
        onTheme(if(index==3)"AMOLED" else "Dark")
    }
    Text("Presets apply theme and accent together. Individual settings remain editable.",style=MaterialTheme.typography.bodySmall)
    SettingsSlider("Card corner radius","Controls the dashboard, transfer cards and setting sections.",style.radius,4,24){StylePrefs019.set(c,"style_radius",it)}
    val density=listOf("Compact","Comfortable","Spacious")
    SettingChoice("Card density",density[style.density],density){StylePrefs019.set(c,"style_density",density.indexOf(it))}
    SettingChoice("Icon style",if(style.monochrome)"Monochrome" else "Colorful",listOf("Colorful","Monochrome")){StylePrefs019.set(c,"style_mono",it=="Monochrome")}
    val fonts=listOf("Sans serif","Serif","Monospace")
    SettingChoice("Typography",fonts[style.font],fonts){StylePrefs019.set(c,"style_font",fonts.indexOf(it))}
    val palettes=listOf("Classic status colors","Accent only","Ocean contrast")
    SettingChoice("Status and progress colors",palettes[style.status],palettes){StylePrefs019.set(c,"style_status",palettes.indexOf(it))}
    Row(verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f)){Text("One-handed navigation");Text("Enable bottom navigation and add a lower-edge menu shortcut.",style=MaterialTheme.typography.bodySmall)}
        Switch(style.oneHand,{StylePrefs019.set(c,"style_one_hand",it)})
    }
    Card(Modifier.fillMaxWidth(),shape=CardShape019(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)){
        Column(Modifier.padding(CardPadding019()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Live preview",style=MaterialTheme.typography.labelMedium)
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                ColorTile(Icons.Default.Description,Color(0xFF7C3AED),36)
                Column(Modifier.weight(1f)){Text("Example.pdf",style=MaterialTheme.typography.titleSmall);Text("Completed",color=StatusColor019("Completed"),style=MaterialTheme.typography.labelSmall)}
            }
            LinearProgressIndicator(progress={1f},modifier=Modifier.fillMaxWidth(),color=StatusColor019("Completed"))
        }
    }
    TextButton(onClick={reset=true}){Text("Reset all appearance and navigation options")}
    if(reset)AlertDialog(onDismissRequest={reset=false},title={Text("Reset appearance?")},text={Text("Restore default theme, layout, icon colors, typography and navigation. Downloads and files remain untouched.")},confirmButton={TextButton(onClick={reset=false;StylePrefs019.reset(c);onTheme("Dark")}){Text("Reset")}},dismissButton={TextButton(onClick={reset=false}){Text("Cancel")}})
}
