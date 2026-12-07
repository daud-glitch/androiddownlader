from pathlib import Path
root=next(Path('source').rglob('Browser.kt')).parent
def edit(file,pairs):
 p=root/file;s=p.read_text()
 for old,new in pairs:
  assert old in s,(file,old[:100])
  s=s.replace(old,new,1)
 p.write_text(s)
edit('Browser.kt',[
 ('read("tabs").take(8).forEach','if(ExtraPrefs.bool(context,"browser_restore",true)) read("tabs").take(8).forEach'),
 ('fun saveTabs() { prefs.edit()','fun saveTabs() { if(!ExtraPrefs.bool(context,"browser_restore",true)){prefs.edit().remove("tabs").remove("selected").apply();return};prefs.edit()'),
 ('fun visit(url: String) { history.remove(url);','fun visit(url: String) { if(!ExtraPrefs.bool(context,"browser_history",true))return;history.remove(url);'),
 ('    fun clearHistory()','    fun importBookmarks(values:List<String>){val merged=(bookmarks.toList()+values.mapNotNull(::webUrl)).distinct().take(1000);bookmarks.clear();bookmarks.addAll(merged);write("bookmarks",bookmarks)}\n    fun clearHistory()'),
 ('settings.javaScriptEnabled = true','settings.javaScriptEnabled = ExtraPrefs.bool(context,"browser_js",true)'),
 ('CookieManager.getInstance().setAcceptThirdPartyCookies(this,false)','CookieManager.getInstance().setAcceptCookie(ExtraPrefs.bool(context,"browser_cookies",true))\n    CookieManager.getInstance().setAcceptThirdPartyCookies(this,false)'),
 ('    val tab = state.active ?: return','    val tab = state.active ?: return\n    val browserContext=androidx.compose.ui.platform.LocalContext.current\n    val bottom=ExtraPrefs.bool(browserContext,"browser_bottom",false)'),
 ('    Column(modifier) {\n        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically) {','    val addressBar: @Composable () -> Unit = {\n        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically) {'),
 ('        if(findOpen) Row','    }\n    Column(modifier) {\n        if(!bottom)addressBar()\n        if(findOpen) Row'),
 ('        Surface(tonalElevation=3.dp) { Row','        if(bottom)addressBar()\n        if(ExtraPrefs.bool(browserContext,"browser_toolbar",true)) Surface(tonalElevation=3.dp) { Row'),
 ('items(urls.filter { BrowserOptions.matches(it,filter) })','items(urls.filter { BrowserOptions.matches(it,filter) }.let{list->if(ExtraPrefs.bool(browserContext,"audio_first",false))list.sortedByDescending{BrowserOptions.matches(it,"Audio")}else list})'),
 ('else items((if(kind=="Bookmarks") state.bookmarks else state.history).toList())','else { if(kind=="Bookmarks") item { BookmarkTransferPanel(state) }; items((if(kind=="Bookmarks") state.bookmarks else state.history).toList())'),
 ('{Text(url,maxLines=3)} }\n    }},confirmButton','{Text(url,maxLines=3)} } }\n    }},confirmButton'),
])
edit('OfflineMedia.kt',[('it.maxParallelDownloads=2','it.maxParallelDownloads=ExtraPrefs.int(app,"offline_parallel",2,1,3)')])
edit('MainActivity.kt',[
 ('BrowserOptionsPanel()','BrowserOptionsPanel()\n                BrowserExtendedPanel()'),
 ('Text("Use the browser media selector for supported authorized resources. Global quality and conversion defaults are not yet available.")','MediaExtendedPanel()'),
 ('text zoom image loading homepage search engine','text zoom image loading homepage search engine address toolbar cookies javascript history tabs'),
 ('video audio hls dash mp4 mp3','video audio hls dash mp4 mp3 parallel'),
])
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text().replace('versionCode = 22','versionCode = 23').replace('versionName = "0.9.8.2"','versionName = "0.9.9"');p.write_text(s)
