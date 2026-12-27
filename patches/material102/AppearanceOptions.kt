package com.ddownloader.app
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow

internal data class AppearanceOptions(val accent:String="Default",val scale:Int=100,val compact:Boolean=true)
internal object AppearancePrefs {
    val state=MutableStateFlow(AppearanceOptions())
    private fun prefs(c:Context)=c.getSharedPreferences("appearance_options",Context.MODE_PRIVATE)
    fun load(c:Context){val p=prefs(c);state.value=AppearanceOptions(p.getString("accent","Default")?:"Default",p.getInt("scale",100).coerceIn(90,120),p.getBoolean("compact",true))}
    fun save(c:Context,v:AppearanceOptions){prefs(c).edit().putString("accent",v.accent).putInt("scale",v.scale).putBoolean("compact",v.compact).apply();state.value=v}
}
@Composable internal fun CustomizedAppearance(options:AppearanceOptions, content:@Composable ()->Unit){
    val c=LocalContext.current
    val styleRevision by UiPrefs.version.collectAsState()
    val style=remember(styleRevision){StylePrefs019.read(c)}
    val base=MaterialTheme.colorScheme
    val dark=androidx.compose.foundation.isSystemInDarkTheme()
    val surface=base.surface
    val isDark=(surface.red+surface.green+surface.blue)/3f<0.5f
    val accent=when(options.accent){
        "Default"->null
        "Blue"->if(isDark)Color(0xFFA8C7FA) else Color(0xFF174EA6)
        "Teal"->if(isDark)Color(0xFF80CBC4) else Color(0xFF00695C)
        "Purple"->if(isDark)Color(0xFFD0BCFF) else Color(0xFF5B3F9B)
        "Orange"->if(isDark)Color(0xFFFFB77C) else Color(0xFF984500)
        else->if(options.accent.matches(Regex("#[0-9A-Fa-f]{6}"))) Color(android.graphics.Color.parseColor(options.accent)) else null
    }
    val t=MaterialTheme.typography
    val f=options.scale/100f
    val typography=remember(t,f,style.font){t.copy(
        bodyLarge=t.bodyLarge.copy(fontFamily=styleFont019(style.font),fontSize=t.bodyLarge.fontSize*f,lineHeight=t.bodyLarge.lineHeight*f),
        bodyMedium=t.bodyMedium.copy(fontFamily=styleFont019(style.font),fontSize=t.bodyMedium.fontSize*f,lineHeight=t.bodyMedium.lineHeight*f),
        bodySmall=t.bodySmall.copy(fontFamily=styleFont019(style.font),fontSize=t.bodySmall.fontSize*f,lineHeight=t.bodySmall.lineHeight*f),
        titleLarge=t.titleLarge.copy(fontFamily=styleFont019(style.font),fontSize=t.titleLarge.fontSize*f,lineHeight=t.titleLarge.lineHeight*f),
        titleMedium=t.titleMedium.copy(fontFamily=styleFont019(style.font),fontSize=t.titleMedium.fontSize*f,lineHeight=t.titleMedium.lineHeight*f),
        headlineSmall=t.headlineSmall.copy(fontFamily=styleFont019(style.font),fontSize=t.headlineSmall.fontSize*f,lineHeight=t.headlineSmall.lineHeight*f),
        labelSmall=t.labelSmall.copy(fontFamily=styleFont019(style.font),fontSize=t.labelSmall.fontSize*f,lineHeight=t.labelSmall.lineHeight*f),
        titleSmall=t.titleSmall.copy(fontFamily=styleFont019(style.font),fontSize=t.titleSmall.fontSize*f,lineHeight=t.titleSmall.lineHeight*f),
        labelLarge=t.labelLarge.copy(fontFamily=styleFont019(style.font),fontSize=t.labelLarge.fontSize*f,lineHeight=t.labelLarge.lineHeight*f)
    )}
    CompositionLocalProvider(LocalStyle019 provides style){
    MaterialTheme(colorScheme=if(accent==null)base else base.copy(primary=accent,onPrimary=if(accent.luminance()>0.179f)Color.Black else Color.White),typography=typography,content=content)
    }
}
@Composable internal fun AppearanceOptionsPanel(){
    val c=LocalContext.current
    val v by AppearancePrefs.state.collectAsState()
    if(android.os.Build.VERSION.SDK_INT>=31){
        ExtraToggle("Use wallpaper colors (Default accent)","ui_dynamic_color",false)
        Text("Unavailable in AMOLED mode. Choose Default accent to use the system palette.",style=MaterialTheme.typography.bodySmall)
    }
    SettingChoice("Accent",v.accent,listOf("Default","Blue","Teal","Purple","Orange")){AppearancePrefs.save(c,v.copy(accent=it))}
    SettingsSlider("Text size (%)","Adjust the application text size.",v.scale,90,120){AppearancePrefs.save(c,v.copy(scale=it))}
    val dashboardRevision by DashboardPrefs.revision.collectAsState()
    val layout=remember(dashboardRevision,v){DashboardPrefs.mode(c)}
    SettingChoice("Download layout",layout,listOf("Compact","Detailed","Grid")){DashboardPrefs.setMode(c,it)}
    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("Show active speed chart",Modifier.weight(1f));Switch(remember(dashboardRevision){DashboardPrefs.graph(c)},{DashboardPrefs.setGraph(c,it)})}
    TextButton(onClick={AppearancePrefs.save(c,AppearanceOptions());DashboardPrefs.setMode(c,"Compact");DashboardPrefs.setGraph(c,true)}){Text("Reset appearance preferences")}
}

@Composable internal fun CustomAccent102(){
    val c=LocalContext.current
    val v by AppearancePrefs.state.collectAsState()
    var hex by remember(v.accent){mutableStateOf(if(v.accent.startsWith("#"))v.accent else "#1765D6")}
    OutlinedTextField(hex,{hex=it},label={Text("Custom HEX accent")},singleLine=true,isError=!hex.matches(Regex("#[0-9A-Fa-f]{6}")),modifier=Modifier.fillMaxWidth())
    if(hex.matches(Regex("#[0-9A-Fa-f]{6}"))){
        val draftColor=Color(android.graphics.Color.parseColor(hex))
        Surface(color=draftColor,shape=RoundedCornerShape(10.dp),modifier=Modifier.fillMaxWidth()){
            Text("Accent preview",Modifier.padding(12.dp),color=if(draftColor.luminance()>0.179f)Color.Black else Color.White)
        }
    }
    TextButton(enabled=hex.matches(Regex("#[0-9A-Fa-f]{6}")),onClick={AppearancePrefs.save(c,v.copy(accent=hex.uppercase()))}){Text("Apply custom color")}
}
