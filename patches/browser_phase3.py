"""Phase 3: improve internal WebView tabs, visible file links and single confirmation."""
from pathlib import Path
import shutil

root = next(Path("source").rglob("MainActivity.kt")).parent
project = next(Path("source").rglob("app/build.gradle.kts")).parent.parent

def edit(file, pairs):
    p=root/file
    code=p.read_text()
    for old,new in pairs:
        assert code.count(old)==1, f"{file} baseline changed: {old[:100]!r}"
        code=code.replace(old,new,1)
    p.write_text(code)

edit("Browser.kt", [
    ('import kotlinx.coroutines.launch\n',''),
    ('private const val HOME = "https://www.google.com/"\n',''),
    ('    var view: WebView? = null', '''    var canBack by mutableStateOf(false)
    var canForward by mutableStateOf(false)
    var lastUsed: Long = 0
    var view: WebView? = null'''),
    ('internal class BrowserState(private val context: Context) {',
     'internal class BrowserState(private val context: Context, initialPending: List<String> = emptyList(), private val onPendingChanged: (List<String>)->Unit = {}) {'),
    ('    var pendingDownload by mutableStateOf<String?>(null)', '''    var pendingDownloads by mutableStateOf(initialPending.fold(emptyList<String>()) { q, url -> BrowserWebPhase3.pending(q,url) })
        private set
    var pendingLinkAction by mutableStateOf<String?>(null)
    private var accessOrder = 0L
    private fun updatePending(next: List<String>) {
        if(next!=pendingDownloads){pendingDownloads=next;onPendingChanged(next)}
    }
    fun offerDownload(raw: String) {
        val before = pendingDownloads
        val accepted = BrowserWebPhase3.draft(raw)
        if (accepted == null) {
            android.widget.Toast.makeText(context,"This link is not a supported ordinary file URL.",android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        updatePending(BrowserWebPhase3.pending(before, accepted))
        if (before == pendingDownloads && accepted !in before)
            android.widget.Toast.makeText(context,"Finish the pending downloads first.",android.widget.Toast.LENGTH_SHORT).show()
    }
    fun discardPending(url: String) { updatePending(pendingDownloads.filterNot { it == url }) }
    fun takePending(url: String) { if(pendingDownloads.firstOrNull()==url)updatePending(pendingDownloads.drop(1)) }'''),
    ('if(ExtraPrefs.bool(context,"browser_restore",true)) read("tabs").take(8).forEach { tabs.add(BrowserTab(initial = it)) }',
     '''if(ExtraPrefs.bool(context,"browser_restore",true)) {
            val restored=runCatching {
                val urls=JSONArray(prefs.getString("tabs","[]"))
                val desktop=JSONArray(prefs.getString("tab_desktop","[]"))
                BrowserWebPhase3.restore((0 until minOf(urls.length(),8)).map {
                    BrowserTabRecordPhase3(urls.optString(it),desktop.optBoolean(it,false))
                })
            }.getOrDefault(emptyList())
            restored.forEach { record -> tabs.add(BrowserTab(initial=record.url).apply { desktop=record.desktop }) }
        }'''),
    ('selected = tabs[prefs.getInt("selected", 0).coerceIn(0, tabs.lastIndex)].id',
     '''selected = tabs[prefs.getInt("selected", 0).coerceIn(0, tabs.lastIndex)].id
        active?.lastUsed = ++accessOrder'''),
    ('fun saveTabs() { if(!ExtraPrefs.bool(context,"browser_restore",true)){prefs.edit().remove("tabs").remove("selected").apply();return};prefs.edit().putString("tabs",JSONArray(tabs.map { it.url }).toString()).putInt("selected",tabs.indexOfFirst { it.id == selected }.coerceAtLeast(0)).apply() }',
     '''fun saveTabs() {
        if(!ExtraPrefs.bool(context,"browser_restore",true)){prefs.edit().remove("tabs").remove("tab_desktop").remove("selected").apply();return}
        prefs.edit().putString("tabs",JSONArray(tabs.map { it.url }).toString())
            .putString("tab_desktop",JSONArray(tabs.map { it.desktop }).toString())
            .putInt("selected",tabs.indexOfFirst { it.id == selected }.coerceAtLeast(0)).apply()
    }'''),
    ('''selected=tab.id
        val retained=tabs.filter{it.id!=tab.id&&it.view!=null}
        retained.dropLast((Performance023.profile(context).views-1).coerceAtLeast(0)).forEach(::dispose)''',
     '''selected=tab.id
        tab.lastUsed=++accessOrder
        trimViews()'''),
    ('fun add(url: String = BrowserOptions.home(context)) { if (tabs.size >= 8) return; val tab = BrowserTab(initial = url); tabs.add(tab); select(tab) }',
     'fun add(url: String = BrowserOptions.home(context)) { if (tabs.size >= 8) return; val valid=webUrl(url)?:return; val tab = BrowserTab(initial = valid); tabs.add(tab); select(tab) }'),
    ('tab.view = null }', 'tab.view = null;tab.canBack=false;tab.canForward=false }'),
    ('fun trimViews(){tabs.filter{it.id!=selected&&it.view!=null}.dropLast((Performance023.profile(context).views-1).coerceAtLeast(0)).forEach(::dispose)}',
     'fun trimViews(){tabs.filter{it.id!=selected&&it.view!=null}.sortedByDescending{it.lastUsed}.drop((Performance023.profile(context).views-1).coerceAtLeast(0)).forEach(::dispose)}'),
    ('@SuppressLint("SetJavaScriptEnabled")', '''private fun applyDesktopMode(view: WebView, desktop: Boolean) {
    view.settings.userAgentString=if(desktop) "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36" else WebSettings.getDefaultUserAgent(view.context)
    view.settings.useWideViewPort=desktop
    view.settings.loadWithOverviewMode=desktop
}
private fun updateNavigation(tab: BrowserTab, view: WebView) { tab.canBack=view.canGoBack();tab.canForward=view.canGoForward() }

@SuppressLint("SetJavaScriptEnabled")'''),
    ('    settings.displayZoomControls = false','    settings.displayZoomControls = false\n    applyDesktopMode(this,tab.desktop)'),
    ('tab.progress = 0 }', 'tab.progress = 0;updateNavigation(tab,view) }'),
    ('tab.progress = 100 }', 'tab.progress = 100;updateNavigation(tab,view) }'),
    ('        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError)', '''        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
            super.doUpdateVisitedHistory(view,url,isReload)
            updateNavigation(tab,view)
        }
        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError)'''),
    ('''setDownloadListener { url, _, _, _, _ -> webUrl(url)?.let { state.pendingDownload = it } }
    setOnLongClickListener { val hit = hitTestResult; val url = when(hit.type) { WebView.HitTestResult.IMAGE_TYPE, WebView.HitTestResult.SRC_ANCHOR_TYPE, WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> webUrl(hit.extra.orEmpty()); else -> null }; if (url != null) { state.pendingDownload = url; true } else false }''',
     '''setDownloadListener { url, _, _, _, _ -> if(state.active?.id==tab.id)state.offerDownload(url.orEmpty()) }
    setOnLongClickListener { val hit = hitTestResult; val url = when(hit.type) { WebView.HitTestResult.IMAGE_TYPE, WebView.HitTestResult.SRC_ANCHOR_TYPE, WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> webUrl(hit.extra.orEmpty()); else -> null }; if (url != null && state.active?.id==tab.id) { state.pendingLinkAction = url; true } else false }'''),
    ('onDownload: (String) -> Unit) {', 'canAcceptDownload: Boolean, activeDraft: String?, onDownload: (String) -> Boolean) {'),
    ('    val tab = state.active ?: return', '''    val tab = state.active ?: return
    LaunchedEffect(state.pendingDownloads,canAcceptDownload,activeDraft) {
        activeDraft?.let(state::discardPending)
        if(canAcceptDownload)state.pendingDownloads.firstOrNull()?.let { url ->
            if(onDownload(url))state.takePending(url)
        }
    }'''),
    ('    var filter by remember(tab.id,tab.url) { mutableStateOf("All") }\n',''),
    ('BackHandler(enabled = focusMode || tab.view?.canGoBack() == true)', 'BackHandler(enabled = focusMode || tab.canBack)'),
    ('DropdownMenuItem(text={Text("Find downloadable media")},onClick={menu=false;scanMedia()})\n                ', ''),
    ('DropdownMenuItem(text={Text("Download current URL")},onClick={state.pendingDownload=tab.url;menu=false})',
     'DropdownMenuItem(text={Text("Download current link")},onClick={state.offerDownload(tab.url);menu=false})'),
    ('''tab.desktop=!tab.desktop;tab.view?.let { v -> v.settings.userAgentString=if(tab.desktop) "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36" else WebSettings.getDefaultUserAgent(v.context);v.settings.useWideViewPort=tab.desktop;v.settings.loadWithOverviewMode=tab.desktop;v.reload() };menu=false''',
     '''tab.desktop=!tab.desktop;tab.view?.let { v -> applyDesktopMode(v,tab.desktop);v.reload() };state.saveTabs();menu=false'''),
    ('if(tab.error.isNotBlank()) Text(tab.error, color=MaterialTheme.colorScheme.error, modifier=Modifier.padding(8.dp))',
     '''if(tab.error.isNotBlank()) Surface(color=MaterialTheme.colorScheme.errorContainer) {
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(tab.error,modifier=Modifier.weight(1f),color=MaterialTheme.colorScheme.onErrorContainer,style=MaterialTheme.typography.bodySmall)
                TextButton(onClick={tab.error="";tab.view?.reload()}){Text("Retry")}
            }
        }'''),
    ('if(ExtraPrefs.bool(browserContext,"toolbar_back",true)) IconButton(onClick={tab.view?.goBack()})','if(ExtraPrefs.bool(browserContext,"toolbar_back",true)) IconButton(enabled=tab.canBack,onClick={tab.view?.goBack()})'),
    ('if(ExtraPrefs.bool(browserContext,"toolbar_forward",true)) IconButton(onClick={tab.view?.goForward()})','if(ExtraPrefs.bool(browserContext,"toolbar_forward",true)) IconButton(enabled=tab.canForward,onClick={tab.view?.goForward()})'),
    ('if(ExtraPrefs.bool(browserContext,"toolbar_reload",true)) IconButton(onClick={tab.view?.reload()}){Icon(Icons.Default.Refresh,"Reload",tint=MaterialTheme.colorScheme.onSurface)}',
     'if(ExtraPrefs.bool(browserContext,"toolbar_reload",true)) IconButton(onClick={if(tab.progress<100){tab.view?.stopLoading();tab.progress=100}else tab.view?.reload()}){Icon(if(tab.progress<100)Icons.Default.Close else Icons.Default.Refresh,if(tab.progress<100)"Stop loading" else "Reload")}'),
    ('if(ExtraPrefs.bool(browserContext,"toolbar_download",true)) IconButton(onClick={state.pendingDownload=tab.url}){Icon(Icons.Default.Download,"Download URL",tint=MaterialTheme.colorScheme.onSurface)}',
     '''if(ExtraPrefs.bool(browserContext,"toolbar_download",true)) IconButton(onClick={smartOpen=true;smartBusy=true;smartResults=emptyList();val view=tab.view;if(view==null){smartBusy=false}else{SmartLinks.scan(view){links->smartResults=links;detectedCount=links.size;smartBusy=false}}}){Icon(Icons.Default.Download,"Find file links")}'''),
    ('TextButton(onClick={smartOpen=false;state.pendingDownload=url})', 'TextButton(onClick={smartOpen=false;state.offerDownload(url)})'),
    ('title={Text("Smart link detection")}', 'title={Text("Downloadable file links")}'),
])
# Remove the old specialized stream scan and duplicate modal. Keep separate
# existing offline-media screens untouched; browser scans visible anchors only.
p=root/"Browser.kt"
s=p.read_text()
start=s.index('    val mediaScope = rememberCoroutineScope()')
end=s.index('    LaunchedEffect(tab.url)',start)
s=s[:start]+s[end:]
start=s.index('            if(!focusMode)ExtendedFloatingActionButton')
end=s.index('\n        }\n        if(bottom',start)
s=s[:start]+s[end:]
start=s.index('    variants?.let')
end=s.index('    panel?.let',start)
s=s[:start]+'''    state.pendingLinkAction?.let { url ->
        AlertDialog(onDismissRequest={state.pendingLinkAction=null},title={Text("Link options")},text={
            Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text(Uri.parse(url).host.orEmpty(),style=MaterialTheme.typography.titleSmall)
                Text(Uri.parse(url).lastPathSegment.orEmpty().ifBlank{"Web link"},style=MaterialTheme.typography.bodySmall,maxLines=2)
                TextButton(onClick={state.pendingLinkAction=null;state.navigate(tab,url)}){Text("Open here")}
                TextButton(enabled=state.tabs.size<8,onClick={state.pendingLinkAction=null;state.add(url)}){Text("Open in new tab")}
                TextButton(onClick={state.pendingLinkAction=null;browserContext.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("Link",url))}){Text("Copy link")}
                TextButton(onClick={state.pendingLinkAction=null;state.offerDownload(url)}){Text("Download link")}
            }
        },confirmButton={TextButton(onClick={state.pendingLinkAction=null}){Text("Close")}})
    }
'''+s[end:]
# The file finder no longer overlays website content. Remove unused count state.
s=s.replace('    var detectedCount by remember(tab.id,tab.url){mutableStateOf<Int?>(null)}\n','')
s=s.replace('detectedCount=links.size;','')
s=s.replace('tabs.forEach { it.view?.clearHistory() }','tabs.forEach { tab -> tab.view?.let{it.clearHistory();updateNavigation(tab,it)} }')
s=s.replace('DropdownMenuItem(text={Text("Stop loading")},onClick={tab.view?.stopLoading();menu=false})','DropdownMenuItem(text={Text("Stop loading")},onClick={tab.view?.stopLoading();tab.progress=100;menu=false},enabled=tab.progress<100)')
# Disabled navigation should retain default disabled colors.
s=s.replace('Icon(Icons.Default.ArrowBack,"Back",tint=MaterialTheme.colorScheme.onSurface)','Icon(Icons.Default.ArrowBack,"Back")')
s=s.replace('Icon(Icons.Default.ArrowForward,"Forward",tint=MaterialTheme.colorScheme.onSurface)','Icon(Icons.Default.ArrowForward,"Forward")')
p.write_text(s)

edit("MainActivity.kt", [
    ('val browserHolder=remember(context){lazy(LazyThreadSafetyMode.NONE){BrowserState(context)}}',
     'var browserPending by rememberSaveable{mutableStateOf(arrayListOf<String>())}\n    val browserHolder=remember(context){lazy(LazyThreadSafetyMode.NONE){BrowserState(context,browserPending.toList()){browserPending=ArrayList(it)}}}'),
    ('addMode=null; downloadTab=0; page=Page.Downloads', 'addMode=null; downloadTab=0; if(page!=Page.Browser)page=Page.Downloads'),
    ('Page.Browser -> BrowserScreen(browserHolder.value,body,onDownload={url->if(runCatching{java.net.URI(url).path.endsWith(".mpd",true)||java.net.URI(url).path.endsWith(".m3u8",true)}.getOrDefault(false)){offlineUrl=url;fileTool="Offline media";page=Page.Files}else{urls=url;addMode="Browser download"}})',
     '''Page.Browser -> BrowserScreen(browserHolder.value,body,canAcceptDownload=addMode==null&&notice==null,activeDraft=if(addMode=="Browser download")urls else null,onDownload={url->
                                if(addMode!=null)false else {urls=url;addMode="Browser download";true}
                            })'''),
])

# Keep existing pure candidate API and its tests. Tighten only the live scan.
p=root/"SmartLinks.kt"
s=p.read_text()
start=s.index('    fun scan(view:WebView')
s=s[:start]+'''    fun scan(view:WebView,done:(List<String>)->Unit){
        val page=view.url.orEmpty()
        // Only ordinary visible document anchors, including explicit download links.
        // No cookies, hidden player requests, media source inspection or stream extraction.
        view.evaluateJavascript("(function(){var out=[],seen=0;for(var a of document.querySelectorAll('a[href]')){if(seen++>=500)break;var s=getComputedStyle(a);if(a.getClientRects().length>0 && s.visibility!=='hidden' && s.visibility!=='collapse' && s.display!=='none')out.push({url:a.href,download:a.hasAttribute('download')});}return out;})()"){raw->
            if(view.url!=page){done(emptyList());return@evaluateJavascript}
            val links=runCatching{val arr=JSONArray(raw);(0 until minOf(arr.length(),500)).mapNotNull{index->
                arr.optJSONObject(index)?.let{BrowserFileAnchorPhase3(it.optString("url"),it.optBoolean("download"))}
            }}.getOrDefault(emptyList())
            done(BrowserWebPhase3.candidates(links))
        }
    }
}
'''
p.write_text(s)
shutil.copyfile("patches/BrowserWebPhase3.kt",root/"BrowserWebPhase3.kt")
shutil.copyfile("tests/BrowserWebPhase3Test.kt",project/"app/src/test/java/com/ddownloader/app/BrowserWebPhase3Test.kt")
print("Phase 3 browser overlay applied; Android build and device checks still required.")
