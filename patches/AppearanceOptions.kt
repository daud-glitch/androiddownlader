package com.ddownloader.app
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow

internal data class AppearanceOptions(val accent:String="Default",val scale:Int=100,val compact:Boolean=false)
internal object AppearancePrefs {
    val state=MutableStateFlow(AppearanceOptions())
    private fun prefs(c:Context)=c.getSharedPreferences("appearance_options",Context.MODE_PRIVATE)
    fun load(c:Context){val p=prefs(c);state.value=AppearanceOptions(p.getString("accent","Default")?:"Default",p.getInt("scale",100).coerceIn(90,120),p.getBoolean("compact",false))}
    fun save(c:Context,v:AppearanceOptions){prefs(c).edit().putString("accent",v.accent).putInt("scale",v.scale).putBoolean("compact",v.compact).apply();state.value=v}
}
@Composable internal fun CustomizedAppearance(options:AppearanceOptions, content:@Composable ()->Unit){
    val base=MaterialTheme.colorScheme
    val dark=androidx.compose.foundation.isSystemInDarkTheme()
    val surface=base.surface
    val isDark=(surface.red+surface.green+surface.blue)/3f<0.5f
    val accent=when(options.accent){
        "Blue"->if(isDark)Color(0xFFA8C7FA) else Color(0xFF174EA6)
        "Teal"->if(isDark)Color(0xFF80CBC4) else Color(0xFF00695C)
        "Purple"->if(isDark)Color(0xFFD0BCFF) else Color(0xFF5B3F9B)
        "Orange"->if(isDark)Color(0xFFFFB77C) else Color(0xFF984500)
        else->null
    }
    val t=MaterialTheme.typography
    val f=options.scale/100f
    val typography=remember(t,f){t.copy(
        bodyLarge=t.bodyLarge.copy(fontSize=t.bodyLarge.fontSize*f,lineHeight=t.bodyLarge.lineHeight*f),
        bodyMedium=t.bodyMedium.copy(fontSize=t.bodyMedium.fontSize*f,lineHeight=t.bodyMedium.lineHeight*f),
        bodySmall=t.bodySmall.copy(fontSize=t.bodySmall.fontSize*f,lineHeight=t.bodySmall.lineHeight*f),
        titleLarge=t.titleLarge.copy(fontSize=t.titleLarge.fontSize*f,lineHeight=t.titleLarge.lineHeight*f),
        titleMedium=t.titleMedium.copy(fontSize=t.titleMedium.fontSize*f,lineHeight=t.titleMedium.lineHeight*f),
        labelLarge=t.labelLarge.copy(fontSize=t.labelLarge.fontSize*f,lineHeight=t.labelLarge.lineHeight*f)
    )}
    MaterialTheme(colorScheme=if(accent==null)base else base.copy(primary=accent,onPrimary=if(isDark)Color.Black else Color.White),typography=typography,content=content)
}
@Composable internal fun AppearanceOptionsPanel(){
    val c=LocalContext.current
    val v by AppearancePrefs.state.collectAsState()
    Text("Accent color",style=MaterialTheme.typography.titleMedium)
    listOf("Default","Blue","Teal","Purple","Orange").forEach{a->Row{RadioButton(v.accent==a,{AppearancePrefs.save(c,v.copy(accent=a))});Text(a,Modifier.padding(top=12.dp))}}
    Text("Text size: "+v.scale+"%")
    Slider(v.scale.toFloat(),{AppearancePrefs.save(c,v.copy(scale=it.toInt()))},valueRange=90f..120f,steps=5)
    Row{Text("Compact download cards",Modifier.weight(1f));Switch(v.compact,{AppearancePrefs.save(c,v.copy(compact=it))})}
    TextButton(onClick={AppearancePrefs.save(c,AppearanceOptions())}){Text("Reset appearance preferences")}
}
