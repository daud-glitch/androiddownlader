package com.ddownloader.app
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import java.net.URI

internal object BrowserOptions {
    private fun prefs(c:Context)=c.getSharedPreferences("browser_options",Context.MODE_PRIVATE)
    fun home(c:Context)=prefs(c).getString("home","https://www.google.com/") ?: "https://www.google.com/"
    fun engine(c:Context)=prefs(c).getString("engine","Google") ?: "Google"
    fun validHome(raw:String)=runCatching{val u=URI(raw.trim());u.scheme=="https" && !u.host.isNullOrBlank() && u.userInfo==null}.getOrDefault(false)
    fun saveHome(c:Context,raw:String){if(validHome(raw))prefs(c).edit().putString("home",raw.trim()).apply()}
    fun saveEngine(c:Context,name:String){prefs(c).edit().putString("engine",name).apply()}
    fun search(c:Context,q:String):String {
        val base=when(engine(c)){"Bing"->"https://www.bing.com/search?q=";"DuckDuckGo"->"https://duckduckgo.com/?q=";else->"https://www.google.com/search?q="}
        return base+Uri.encode(q)
    }
    fun matches(url:String,kind:String):Boolean {
        val ext=runCatching{URI(url).path.substringAfterLast('.').lowercase()}.getOrDefault("")
        return when(kind){"Video"->ext in setOf("mp4","webm","ts");"Audio"->ext in setOf("mp3","aac","m4a","wav","flac","ogg");"Stream"->ext in setOf("m3u8","mpd");else->true}
    }
}
@Composable internal fun BrowserOptionsPanel(){
    val c=androidx.compose.ui.platform.LocalContext.current
    var home by remember { mutableStateOf(BrowserOptions.home(c)) }
    var engine by remember { mutableStateOf(BrowserOptions.engine(c)) }
    OutlinedTextField(home,{home=it},label={Text("Homepage (HTTPS)")},singleLine=true,modifier=Modifier.fillMaxWidth(),isError=!BrowserOptions.validHome(home))
    TextButton(enabled=BrowserOptions.validHome(home),onClick={BrowserOptions.saveHome(c,home)}){Text("Save homepage")}
    Text("Default search engine")
    listOf("Google","Bing","DuckDuckGo").forEach { name -> Row { RadioButton(selected=engine==name,onClick={engine=name;BrowserOptions.saveEngine(c,name)});Text(name) } }
    Text("Camera, microphone and location requests remain denied by default.",style=MaterialTheme.typography.bodySmall)
}
