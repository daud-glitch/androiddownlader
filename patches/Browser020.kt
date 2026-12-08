package com.ddownloader.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.webkit.WebView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

internal object BrowserRules020 {
    fun suggestions(query:String,history:List<String>,bookmarks:List<String>):List<String>{
        val q=query.trim()
        if(q.length<2)return emptyList()
        return (bookmarks+history).asSequence().filter{it.contains(q,true)}.distinct().take(5).toList()
    }
    fun host(url:String)=runCatching{java.net.URI(url).host.orEmpty()}.getOrDefault("")
}
internal fun snapshot020(view:WebView?):Bitmap?{
    if(view==null||view.width<=0||view.height<=0)return null
    return runCatching{
        val scale=minOf(1f,240f/view.width,150f/view.height)
        val bitmap=Bitmap.createBitmap((view.width*scale).toInt().coerceAtLeast(1),(view.height*scale).toInt().coerceAtLeast(1),Bitmap.Config.RGB_565)
        Canvas(bitmap).apply{scale(scale,scale);view.draw(this)}
        bitmap
    }.getOrNull()
}
@Composable internal fun BrowserTabs020(state:BrowserState,onClose:()->Unit){
    // At most two live WebViews; capture small in-memory previews only while this panel is open.
    val previews=remember{state.tabs.mapNotNull{t->snapshot020(t.view)?.let{t.id to it}}.toMap()}
    DisposableEffect(previews){onDispose{previews.values.forEach{it.recycle()}}}
    AlertDialog(onDismissRequest=onClose,title={Text("Tabs · "+state.tabs.size)},text={
        LazyColumn(Modifier.heightIn(max=440.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            items(state.tabs,key={it.id}){tab->
                Card(onClick={state.select(tab);onClose()},modifier=Modifier.fillMaxWidth(),shape=CardShape019()){
                    Column(Modifier.padding(10.dp)){
                        previews[tab.id]?.let{Image(it.asImageBitmap(),contentDescription="Tab preview",modifier=Modifier.fillMaxWidth().height(92.dp),contentScale=ContentScale.Fit)}
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f)){
                                Text(tab.title,style=MaterialTheme.typography.titleSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                                Text(BrowserRules020.host(tab.url),style=MaterialTheme.typography.bodySmall,maxLines=1)
                                if(state.selected==tab.id)Text("Current tab",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick={state.remove(tab)}){Icon(Icons.Default.Close,"Close tab")}
                        }
                    }
                }
            }
        }
    },confirmButton={TextButton(enabled=state.tabs.size<8,onClick={state.add();onClose()}){Text("New tab")}},dismissButton={TextButton(onClick=onClose){Text("Close")}})
}
@Composable internal fun BrowserSiteInfo020(tab:BrowserTab,onClose:()->Unit){
    val uri=Uri.parse(tab.url)
    AlertDialog(onDismissRequest=onClose,title={Text("Website information")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(uri.host.orEmpty(),style=MaterialTheme.typography.titleMedium)
            Text(if(uri.scheme=="https")"HTTPS address" else "HTTP address — not encrypted")
            Text("An HTTPS address alone does not establish that a site is trustworthy.",style=MaterialTheme.typography.bodySmall)
            if(tab.error.isNotBlank())Text(tab.error,color=MaterialTheme.colorScheme.error)
            Text("Camera, microphone and location permissions are denied by the browser.",style=MaterialTheme.typography.bodySmall)
        }
    },confirmButton={TextButton(onClick=onClose){Text("Close")}})
}
@Composable internal fun BrowserLibrary020(state:BrowserState,kind:String,onChoose:(String)->Unit,onClose:()->Unit){
    var query by remember(kind){mutableStateOf("")}
    var confirm by remember{mutableStateOf(false)}
    val values=if(kind=="Bookmarks")state.bookmarks else state.history
    val matches=values.filter{it.contains(query,true)}
    AlertDialog(onDismissRequest=onClose,title={Text(kind)},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedTextField(query,{query=it},singleLine=true,label={Text("Search "+kind.lowercase())},modifier=Modifier.fillMaxWidth())
            if(kind=="Bookmarks")BookmarkTransferPanel(state)
            else TextButton(onClick={confirm=true}){Text("Clear history")}
            LazyColumn(Modifier.heightIn(max=340.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                if(matches.isEmpty())item{Text("No matching entries")}
                items(matches,key={it}){url->
                    Surface(onClick={onChoose(url);onClose()},shape=RoundedCornerShape(10.dp),color=MaterialTheme.colorScheme.surfaceVariant){
                        Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                            ColorTile(if(kind=="Bookmarks")Icons.Default.Star else Icons.Default.History,Color(0xFF2563EB),32)
                            Column(Modifier.weight(1f)){Text(BrowserRules020.host(url),style=MaterialTheme.typography.titleSmall);Text(url,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall)}
                            if(kind=="Bookmarks")IconButton(onClick={state.toggleBookmark(url)}){Icon(Icons.Default.Close,"Remove bookmark")}
                        }
                    }
                }
            }
        }
    },confirmButton={TextButton(onClick=onClose){Text("Close")}})
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Clear browsing history?")},text={Text("Saved browsing history will be cleared. Bookmarks and downloads remain.")},confirmButton={TextButton(onClick={state.clearHistory();confirm=false}){Text("Clear")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
}
