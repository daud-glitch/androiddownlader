package com.ddownloader.app

import kotlinx.coroutines.launch

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONArray
import java.util.UUID

private const val HOME = "https://www.google.com/"
private fun webUrl(raw: String): String? = runCatching {
    val u = java.net.URI(raw.trim())
    if (u.scheme?.lowercase() in listOf("https", "http") && !u.host.isNullOrBlank() && u.userInfo == null) u.toString() else null
}.getOrNull()
private fun addressUrl(context: Context, raw: String): String {
    val s = raw.trim()
    return webUrl(s) ?: (if (!s.contains(' ') && s.contains('.')) webUrl("https://$s") else null)
        ?: BrowserOptions.search(context,s)
}
internal class BrowserTab(val id: String = UUID.randomUUID().toString(), initial: String) {
    var url by mutableStateOf(initial)
    var title by mutableStateOf("New tab")
    var progress by mutableIntStateOf(0)
    var desktop by mutableStateOf(false)
    var error by mutableStateOf("")
    var view: WebView? = null
}
internal class BrowserState(private val context: Context) {
    private val prefs = context.getSharedPreferences("browser", Context.MODE_PRIVATE)
    val tabs = mutableStateListOf<BrowserTab>()
    val bookmarks = mutableStateListOf<String>()
    val history = mutableStateListOf<String>()
    var selected by mutableStateOf("")
    var pendingDownload by mutableStateOf<String?>(null)
    val active get() = tabs.firstOrNull { it.id == selected }
    init {
        bookmarks.addAll(read("bookmarks")); history.addAll(read("history"))
        if(ExtraPrefs.bool(context,"browser_restore",true)) read("tabs").take(8).forEach { tabs.add(BrowserTab(initial = it)) }
        if (tabs.isEmpty()) tabs.add(BrowserTab(initial = BrowserOptions.home(context)))
        selected = tabs[prefs.getInt("selected", 0).coerceIn(0, tabs.lastIndex)].id
    }
    private fun read(key: String): List<String> = runCatching { val a = JSONArray(prefs.getString(key,"[]")); (0 until a.length()).mapNotNull { webUrl(a.getString(it)) } }.getOrDefault(emptyList())
    private fun write(key: String, values: List<String>) { prefs.edit().putString(key, JSONArray(values).toString()).apply() }
    fun saveTabs() { if(!ExtraPrefs.bool(context,"browser_restore",true)){prefs.edit().remove("tabs").remove("selected").apply();return};prefs.edit().putString("tabs",JSONArray(tabs.map { it.url }).toString()).putInt("selected",tabs.indexOfFirst { it.id == selected }.coerceAtLeast(0)).apply() }
    fun select(tab: BrowserTab) {
        selected=tab.id
        val retained=tabs.filter{it.id!=tab.id&&it.view!=null}
        retained.dropLast((Performance023.profile(context).views-1).coerceAtLeast(0)).forEach(::dispose)
        saveTabs()
    }
    fun add(url: String = BrowserOptions.home(context)) { if (tabs.size >= 8) return; val tab = BrowserTab(initial = url); tabs.add(tab); select(tab) }
    fun remove(tab: BrowserTab) { val index = tabs.indexOf(tab); dispose(tab); tabs.remove(tab); if (tabs.isEmpty()) add(); else if (selected == tab.id) select(tabs[index.coerceAtMost(tabs.lastIndex)]); saveTabs() }
    fun visit(url: String) { if(!ExtraPrefs.bool(context,"browser_history",true))return;history.remove(url); history.add(0,url); while(history.size > 200) history.removeAt(history.lastIndex); write("history",history) }
    fun toggleBookmark(url: String) { if (!bookmarks.remove(url)) bookmarks.add(0,url); write("bookmarks",bookmarks) }
    fun importBookmarks(values:List<String>){val merged=(bookmarks.toList()+values.mapNotNull(::webUrl)).distinct().take(1000);bookmarks.clear();bookmarks.addAll(merged);write("bookmarks",bookmarks)}
    fun clearHistory() { history.clear(); write("history",history); tabs.forEach { it.view?.clearHistory() } }
    fun navigate(tab: BrowserTab, raw: String) { val url = addressUrl(context,raw); tab.url = url; tab.error = ""; tab.view?.loadUrl(url); saveTabs() }
    private fun dispose(tab: BrowserTab) { tab.view?.let { (it.parent as? ViewGroup)?.removeView(it); it.stopLoading(); it.destroy() }; tab.view = null }
    fun closeOthers() { tabs.filter { it.id != selected }.toList().forEach(::remove) }
    fun duplicate() { active?.let { add(it.url) } }
    fun home(tab: BrowserTab) { navigate(tab,BrowserOptions.home(context)) }
    fun trimViews(){tabs.filter{it.id!=selected&&it.view!=null}.dropLast((Performance023.profile(context).views-1).coerceAtLeast(0)).forEach(::dispose)}
    fun close() { saveTabs(); tabs.forEach(::dispose) }
}
@SuppressLint("SetJavaScriptEnabled")
private fun createBrowser(context: Context, tab: BrowserTab, state: BrowserState): WebView = WebView(context).apply {
    settings.javaScriptEnabled = ExtraPrefs.bool(context,"browser_js",true)
    settings.domStorageEnabled = true
    settings.textZoom = ExtraPrefs.int(context,"zoom",100,75,200)
    settings.loadsImagesAutomatically = ExtraPrefs.bool(context,"images",true)
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    settings.safeBrowsingEnabled = true
    settings.javaScriptCanOpenWindowsAutomatically = false
    settings.setSupportMultipleWindows(true)
    settings.mediaPlaybackRequiresUserGesture = true
    settings.builtInZoomControls = true
    settings.displayZoomControls = false
    CookieManager.getInstance().setAcceptCookie(ExtraPrefs.bool(context,"browser_cookies",true))
    CookieManager.getInstance().setAcceptThirdPartyCookies(this,false)
    webViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            if(!request.isForMainFrame && PrivacyPrefs.enabled(context) && TrackerRules.blocked(request.url.host) && request.url.host != Uri.parse(tab.url).host) return WebResourceResponse("text/plain","UTF-8",java.io.ByteArrayInputStream(byteArrayOf()))
            return null
        }
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = webUrl(request.url.toString()) == null
        override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) { tab.error = ""; webUrl(url)?.let { tab.url = it }; view.settings.textZoom=ExtraPrefs.int(context,"site_zoom_"+Uri.parse(url).host.orEmpty(),ExtraPrefs.int(context,"zoom",100,75,200),75,200); tab.progress = 0 }
        override fun onPageFinished(view: WebView, url: String) { webUrl(url)?.let { tab.url = it; state.visit(it); state.saveTabs() }; tab.progress = 100 }
        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) { if(request.isForMainFrame) tab.error = error.description.toString() }
        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: android.net.http.SslError) { handler.cancel(); tab.error = "Secure connection failed" }
    }
    webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) { tab.progress = newProgress }
        override fun onReceivedTitle(view: WebView, title: String?) { tab.title = title ?: "Browser" }
        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean = false
        override fun onPermissionRequest(request: PermissionRequest) { request.deny() }
        override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) { callback.invoke(origin,false,false) }
    }
    setDownloadListener { url, _, _, _, _ -> webUrl(url)?.let { state.pendingDownload = it } }
    setOnLongClickListener { val hit = hitTestResult; val url = when(hit.type) { WebView.HitTestResult.IMAGE_TYPE, WebView.HitTestResult.SRC_ANCHOR_TYPE, WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> webUrl(hit.extra.orEmpty()); else -> null }; if (url != null) { state.pendingDownload = url; true } else false }
    loadUrl(tab.url)
    tab.view = this
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun BrowserScreen(state: BrowserState, modifier: Modifier = Modifier, onDownload: (String) -> Unit) {
    val performanceRevision by Performance023.revision.collectAsState()
    LaunchedEffect(performanceRevision){state.trimViews()}
    val tab = state.active ?: return
    DisposableEffect(tab.id){
        onDispose{tab.view?.onPause()}
    }

    val browserContext=androidx.compose.ui.platform.LocalContext.current
    val bottom=ExtraPrefs.bool(browserContext,"browser_bottom",false)
    var smartOpen by remember(tab.id,tab.url){mutableStateOf(false)}
    var smartBusy by remember(tab.id,tab.url){mutableStateOf(false)}
    var smartResults by remember(tab.id,tab.url){mutableStateOf<List<String>>(emptyList())}
    var siteInfo by remember(tab.id){mutableStateOf(false)}
    var focusMode by remember{mutableStateOf(false)}
    var suggestionsOpen by remember(tab.id){mutableStateOf(false)}
    var detectedCount by remember(tab.id,tab.url){mutableStateOf<Int?>(null)}
    var siteOptions by remember(tab.id){mutableStateOf(false)}
    var findOpen by remember(tab.id) { mutableStateOf(false) }
    var findText by remember(tab.id) { mutableStateOf("") }
    var filter by remember(tab.id,tab.url) { mutableStateOf("All") }
    var address by remember(tab.id) { mutableStateOf(tab.url) }
    var menu by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf<String?>(null) }
    val mediaScope = rememberCoroutineScope()
    var variants by remember(tab.id,tab.url) { mutableStateOf<List<HlsVariant>?>(null) }
    var variantError by remember(tab.id,tab.url) { mutableStateOf<String?>(null) }
    var media by remember(tab.id,tab.url) { mutableStateOf<List<String>?>(null) }
    val scanMedia = {
        val origin = tab.url
        tab.view?.evaluateJavascript("""JSON.stringify(Array.from(document.querySelectorAll('video[src],audio[src],video source[src],audio source[src],a[download][href]')).map(e => e.currentSrc || e.src || e.href).filter(Boolean).slice(0,200))""") { raw ->
            if (tab.url == origin && state.active?.id == tab.id) {
                media = runCatching {
                    val decoded = org.json.JSONTokener(raw).nextValue() as String
                    val a = JSONArray(decoded)
                    (0 until a.length()).mapNotNull { webUrl(a.getString(it)) }.filter { url ->
                        java.net.URI(url).path.substringAfterLast('.').lowercase() in setOf("mp4","webm","mp3","aac","m4a","wav","flac","ogg","m3u8","mpd","ts")
                    }.distinct()
                }.getOrDefault(emptyList())
            }
        }
        Unit
    }
    LaunchedEffect(tab.url) { address = tab.url }
    BackHandler(enabled = focusMode || tab.view?.canGoBack() == true) { if(focusMode)focusMode=false else tab.view?.goBack() }
    val suggestions=if(suggestionsOpen&&ExtraPrefs.bool(browserContext,"browser_history",true))BrowserRules020.suggestions(address,state.history,state.bookmarks)else emptyList()
    val addressBar: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(start=12.dp,end=4.dp,top=6.dp,bottom=6.dp),verticalAlignment=Alignment.CenterVertically) {
            OutlinedTextField(address,{address=it;suggestionsOpen=true},modifier=Modifier.weight(1f),singleLine=true,shape=androidx.compose.foundation.shape.RoundedCornerShape(28.dp),textStyle=MaterialTheme.typography.bodyMedium,placeholder={Text("Search or enter URL")},leadingIcon={IconButton(onClick={siteInfo=true}){Icon(Icons.Default.Info,"Website information")}},keyboardOptions=KeyboardOptions(imeAction=ImeAction.Go),keyboardActions=KeyboardActions(onGo={suggestionsOpen=false;state.navigate(tab,address)}),trailingIcon={IconButton(onClick={suggestionsOpen=false;state.navigate(tab,address)}){Icon(Icons.Default.ArrowForward,"Go")}})
            OutlinedButton(onClick={panel="Tabs"},contentPadding=PaddingValues(horizontal=8.dp),modifier=Modifier.widthIn(min=40.dp)) { Text("${state.tabs.size}",style=MaterialTheme.typography.labelLarge) }
            Box { IconButton(onClick={menu=true}){Icon(Icons.Default.MoreVert,"Browser options")}; DropdownMenu(expanded=menu,onDismissRequest={menu=false}) {
                DropdownMenuItem(text={Text("New tab")},onClick={state.add();menu=false},enabled=state.tabs.size<8)
                DropdownMenuItem(text={Text(if(tab.url in state.bookmarks) "Remove bookmark" else "Bookmark page")},onClick={state.toggleBookmark(tab.url);menu=false})
                DropdownMenuItem(text={Text("Find downloadable files")},onClick={
                    menu=false;smartOpen=true;smartBusy=true;smartResults=emptyList()
                    val view=tab.view
                    if(view==null){smartBusy=false}else{SmartLinks.scan(view){links->smartResults=links;detectedCount=links.size;smartBusy=false}}
                })
                DropdownMenuItem(text={Text("Website information")},onClick={menu=false;siteInfo=true})
                DropdownMenuItem(text={Text(if(focusMode)"Exit focus mode" else "Focus mode")},onClick={menu=false;focusMode=!focusMode})
                DropdownMenuItem(text={Text("Site text size")},onClick={siteOptions=true;menu=false})
                DropdownMenuItem(text={Text("Clear browser cache")},onClick={tab.view?.clearCache(true);menu=false})
                DropdownMenuItem(text={Text("Duplicate tab")},onClick={state.duplicate();menu=false},enabled=state.tabs.size<8)
                DropdownMenuItem(text={Text("Close other tabs")},onClick={state.closeOthers();menu=false},enabled=state.tabs.size>1)
                DropdownMenuItem(text={Text("Find in page")},onClick={findOpen=true;menu=false})
                DropdownMenuItem(text={Text("Stop loading")},onClick={tab.view?.stopLoading();menu=false})
                DropdownMenuItem(text={Text("Bookmarks")},onClick={panel="Bookmarks";menu=false})
                DropdownMenuItem(text={Text("History")},onClick={panel="History";menu=false})
                DropdownMenuItem(text={Text(if(tab.desktop) "Mobile site" else "Desktop site")},onClick={tab.desktop=!tab.desktop;tab.view?.let { v -> v.settings.userAgentString=if(tab.desktop) "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36" else WebSettings.getDefaultUserAgent(v.context);v.settings.useWideViewPort=tab.desktop;v.settings.loadWithOverviewMode=tab.desktop;v.reload() };menu=false})
                DropdownMenuItem(text={Text("Find downloadable media")},onClick={menu=false;scanMedia()})
                DropdownMenuItem(text={Text("Download current URL")},onClick={state.pendingDownload=tab.url;menu=false})
            } }
        }
    }
    Column(modifier) {
        if(!bottom&&!focusMode)addressBar()
        if(!bottom&&!focusMode&&suggestions.isNotEmpty())Column(Modifier.fillMaxWidth().padding(horizontal=8.dp)){
            suggestions.forEach{url->TextButton(onClick={suggestionsOpen=false;state.navigate(tab,url)}){Text(url,maxLines=1)}}
        }
        if(focusMode)TextButton(onClick={focusMode=false}){Text("Exit focus mode")}

        if(findOpen) Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){
            OutlinedTextField(findText,{findText=it;tab.view?.findAllAsync(it)},singleLine=true,label={Text("Find in page")},modifier=Modifier.weight(1f))
            TextButton(onClick={tab.view?.findNext(false)}){Text("Prev")}
            TextButton(onClick={tab.view?.findNext(true)}){Text("Next")}
            IconButton(onClick={findOpen=false;tab.view?.clearMatches()}){Icon(Icons.Default.Close,"Close find")}
        }
        if(tab.progress<100) LinearProgressIndicator(progress={tab.progress/100f},modifier=Modifier.fillMaxWidth())
        if(tab.error.isNotBlank()) Text(tab.error, color=MaterialTheme.colorScheme.error, modifier=Modifier.padding(8.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) { key(tab.id) { AndroidView(factory={ctx -> (tab.view ?: createBrowser(ctx,tab,state)).also { (it.parent as? ViewGroup)?.removeView(it);it.onResume() }}, modifier=Modifier.fillMaxSize()) }
            if(!focusMode)ExtendedFloatingActionButton(onClick={
                smartOpen=true;smartBusy=true;smartResults=emptyList()
                val view=tab.view
                if(view==null){smartBusy=false}else{SmartLinks.scan(view){links->smartResults=links;detectedCount=links.size;smartBusy=false}}
            },modifier=Modifier.align(Alignment.BottomEnd).padding(16.dp),icon={Icon(Icons.Default.Download,"Find downloadable files")},text={Text(when(detectedCount){null->"Find files";0->"No files";else->"Files ("+detectedCount+")"})})

        }
        if(bottom&&!focusMode&&suggestions.isNotEmpty())Column(Modifier.fillMaxWidth().padding(horizontal=8.dp)){
            suggestions.forEach{url->TextButton(onClick={suggestionsOpen=false;state.navigate(tab,url)}){Text(url,maxLines=1)}}
        }
        if(bottom&&!focusMode)addressBar()
        if(!focusMode&&ExtraPrefs.bool(browserContext,"browser_toolbar",true)) Surface(tonalElevation=3.dp) { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
            if(ExtraPrefs.bool(browserContext,"toolbar_back",true)) IconButton(onClick={tab.view?.goBack()}){Icon(Icons.Default.ArrowBack,"Back",tint=MaterialTheme.colorScheme.onSurface)}
            if(ExtraPrefs.bool(browserContext,"toolbar_forward",true)) IconButton(onClick={tab.view?.goForward()}){Icon(Icons.Default.ArrowForward,"Forward",tint=MaterialTheme.colorScheme.onSurface)}
            if(ExtraPrefs.bool(browserContext,"toolbar_reload",true)) IconButton(onClick={tab.view?.reload()}){Icon(Icons.Default.Refresh,"Reload",tint=MaterialTheme.colorScheme.onSurface)}
            if(ExtraPrefs.bool(browserContext,"toolbar_home",true)) IconButton(onClick={state.home(tab)}){Icon(Icons.Default.Home,"Home",tint=MaterialTheme.colorScheme.onSurface)}
            if(ExtraPrefs.bool(browserContext,"toolbar_bookmark",true)) IconButton(onClick={state.toggleBookmark(tab.url)}){Icon(if(tab.url in state.bookmarks) Icons.Default.Star else Icons.Default.StarBorder,"Bookmark")}
            if(ExtraPrefs.bool(browserContext,"toolbar_download",true)) IconButton(onClick={state.pendingDownload=tab.url}){Icon(Icons.Default.Download,"Download URL",tint=MaterialTheme.colorScheme.onSurface)}
        } }
    }
    if(smartOpen) { AlertDialog(onDismissRequest={smartOpen=false},title={Text("Smart link detection")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Public file links on the current page. Select a file you have permission to save.",style=MaterialTheme.typography.bodySmall)
            if(smartBusy)LinearProgressIndicator(Modifier.fillMaxWidth())
            else if(smartResults.isEmpty())Text("No supported file links found. Use the website's normal download button if available.")
            else LazyColumn(Modifier.heightIn(max=360.dp)){
                items(smartResults){url->
                    TextButton(onClick={smartOpen=false;state.pendingDownload=url}){
                        Column(Modifier.fillMaxWidth()){
                            Text(Uri.parse(url).lastPathSegment.orEmpty(),maxLines=2)
                            Text(Uri.parse(url).host.orEmpty(),style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    },confirmButton={TextButton(onClick={smartOpen=false}){Text("Close")}}) }
    if(siteOptions){
        val host=Uri.parse(tab.url).host.orEmpty()
        var siteZoom by remember(host){mutableIntStateOf(ExtraPrefs.int(browserContext,"site_zoom_"+host,ExtraPrefs.int(browserContext,"zoom",100,75,200),75,200))}
        AlertDialog(onDismissRequest={siteOptions=false},title={Text("Text size: "+host)},text={Column{Text(siteZoom.toString()+"%");Slider(siteZoom.toFloat(),{siteZoom=it.toInt()},valueRange=75f..200f)}},confirmButton={TextButton(onClick={ExtraPrefs.put(browserContext,"site_zoom_"+host,siteZoom);tab.view?.settings?.textZoom=siteZoom;siteOptions=false}){Text("Save")}},dismissButton={TextButton(onClick={siteOptions=false}){Text("Cancel")}})
    }
    variants?.let { choices -> AlertDialog(onDismissRequest={variants=null},title={Text("Select stream quality")},text={LazyColumn(Modifier.heightIn(max=320.dp)){items(choices){v->TextButton(onClick={variants=null;state.pendingDownload=v.url}){Text(v.label)}}}},confirmButton={TextButton(onClick={variants=null}){Text("Close")}}) }
    variantError?.let { error -> AlertDialog(onDismissRequest={variantError=null},title={Text("Playlist unavailable")},text={Text(error)},confirmButton={TextButton(onClick={variantError=null}){Text("Close")}}) }
    media?.let { urls -> AlertDialog(onDismissRequest={media=null},title={Text("Downloadable media")},text={Column {
        Text("Only download media you own or have permission to save.")
        if(urls.isEmpty()) Text("No supported direct media links found.")
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
            listOf("All","Video","Audio","Stream").forEach { kind -> FilterChip(selected=filter==kind,onClick={filter=kind},label={Text(kind)}) }
        }
        LazyColumn(Modifier.heightIn(max=320.dp)) { items(urls.filter { BrowserOptions.matches(it,filter) }.let{list->if(ExtraPrefs.bool(browserContext,"audio_first",false))list.sortedByDescending{BrowserOptions.matches(it,"Audio")}else list}) { url -> TextButton(onClick={media=null; if(java.net.URI(url).path.endsWith(".m3u8",true)) { mediaScope.launch { val r=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){runCatching{fetchVariants(url)}}; r.onSuccess { if(it.isEmpty()) state.pendingDownload=url else variants=MediaDefaults.ordered(browserContext,it) }.onFailure{variantError=it.message?:"Cannot inspect playlist"} } } else state.pendingDownload=url}) { Text(java.net.URI(url).path.substringAfterLast('/') + "\n" + url,maxLines=3) } } }
    }},confirmButton={TextButton(onClick={media=null}){Text("Close")}}) }
    state.pendingDownload?.let { url -> AlertDialog(onDismissRequest={state.pendingDownload=null},title={Text("Download link")},text={Text(url)},confirmButton={TextButton(onClick={state.pendingDownload=null;onDownload(url)}){Text("Continue")}},dismissButton={TextButton(onClick={state.pendingDownload=null}){Text("Cancel")}}) }
    panel?.let{kind->
        if(kind=="Tabs")BrowserTabs020(state){panel=null}
        else BrowserLibrary020(state,kind,{url->state.navigate(tab,url)},{panel=null})
    }
    if(siteInfo)BrowserSiteInfo020(tab){siteInfo=false}

}
