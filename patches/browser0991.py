from pathlib import Path
root=next(Path('source').rglob('Browser.kt')).parent
def edit(file,pairs):
 p=root/file;s=p.read_text()
 for old,new in pairs:
  assert old in s,(file,old[:100])
  s=s.replace(old,new,1)
 p.write_text(s)
edit('Browser.kt',[
 ('else variants=it','else variants=MediaDefaults.ordered(browserContext,it)'),
 ('IconButton(onClick={tab.view?.goBack()})','if(ExtraPrefs.bool(browserContext,"toolbar_back",true)) IconButton(onClick={tab.view?.goBack()})'),
 ('IconButton(onClick={tab.view?.goForward()})','if(ExtraPrefs.bool(browserContext,"toolbar_forward",true)) IconButton(onClick={tab.view?.goForward()})'),
 ('IconButton(onClick={tab.view?.reload()})','if(ExtraPrefs.bool(browserContext,"toolbar_reload",true)) IconButton(onClick={tab.view?.reload()})'),
 ('IconButton(onClick={state.home(tab)})','if(ExtraPrefs.bool(browserContext,"toolbar_home",true)) IconButton(onClick={state.home(tab)})'),
 ('IconButton(onClick={state.toggleBookmark(tab.url)})','if(ExtraPrefs.bool(browserContext,"toolbar_bookmark",true)) IconButton(onClick={state.toggleBookmark(tab.url)})'),
 ('IconButton(onClick={state.pendingDownload=tab.url})','if(ExtraPrefs.bool(browserContext,"toolbar_download",true)) IconButton(onClick={state.pendingDownload=tab.url})'),
 ('    var findOpen by remember(tab.id)','    var siteOptions by remember(tab.id){mutableStateOf(false)}\n    var findOpen by remember(tab.id)'),
 ('                DropdownMenuItem(text={Text("Duplicate tab")}', '''                DropdownMenuItem(text={Text("Site text size")},onClick={siteOptions=true;menu=false})
                DropdownMenuItem(text={Text("Clear browser cache")},onClick={tab.view?.clearCache(true);menu=false})
                DropdownMenuItem(text={Text("Duplicate tab")}'''),
 ('    variants?.let { choices ->','''    if(siteOptions){
        val host=Uri.parse(tab.url).host.orEmpty()
        var siteZoom by remember(host){mutableIntStateOf(ExtraPrefs.int(browserContext,"site_zoom_"+host,ExtraPrefs.int(browserContext,"zoom",100,75,200),75,200))}
        AlertDialog(onDismissRequest={siteOptions=false},title={Text("Text size: "+host)},text={Column{Text(siteZoom.toString()+"%");Slider(siteZoom.toFloat(),{siteZoom=it.toInt()},valueRange=75f..200f)}},confirmButton={TextButton(onClick={ExtraPrefs.put(browserContext,"site_zoom_"+host,siteZoom);tab.view?.settings?.textZoom=siteZoom;siteOptions=false}){Text("Save")}},dismissButton={TextButton(onClick={siteOptions=false}){Text("Cancel")}})
    }
    variants?.let { choices ->'''),
 ('tab.error = ""; webUrl(url)?.let { tab.url = it }; tab.progress = 0','tab.error = ""; webUrl(url)?.let { tab.url = it }; view.settings.textZoom=ExtraPrefs.int(context,"site_zoom_"+Uri.parse(url).host.orEmpty(),ExtraPrefs.int(context,"zoom",100,75,200),75,200); tab.progress = 0'),
])
edit('MediaPanel.kt',[
 ('Mp3Encoder.convert(c,a,f)','Mp3Encoder.convert(c,a,f,MediaDefaults.bitrate(c))'),
 ('Text("Convert to MP3 (128 kbps)")','Text("Convert to MP3 ("+MediaDefaults.bitrate(c)+" kbps)")'),
 ('        if(busy) LinearProgressIndicator','''        Button(enabled=video!=null&&!busy,onClick={val v=video!!;busy=true;result=null;scope.launch{
            try{val f=File.createTempFile("remux-",".mp4",c.cacheDir);withContext(Dispatchers.IO){MediaDefaults.remux(c,v,f)};result=f;status="MP4 ready to export"}
            catch(e:CancellationException){throw e}catch(e:Exception){status=e.message?:"Unsupported media format"}finally{busy=false}
        }}){Text("Remux selected video to MP4")}
        if(busy) LinearProgressIndicator'''),
 ('catch(e:Exception){status=e.message?:"Processing failed"}','catch(e:CancellationException){throw e}catch(e:Exception){status=e.message?:"Processing failed"}'),
])
edit('LibraryPlayerActivity.kt',[
 ('setShowSubtitleButton(true)','''setShowSubtitleButton(true);subtitleView?.apply{
                setFractionalTextSize(androidx.media3.ui.SubtitleView.DEFAULT_TEXT_SIZE_FRACTION*ExtraPrefs.int(this@LibraryPlayerActivity,"subtitle_size",100,75,200)/100f)
                if(ExtraPrefs.bool(this@LibraryPlayerActivity,"subtitle_yellow",false))setStyle(androidx.media3.ui.CaptionStyleCompat(android.graphics.Color.YELLOW,android.graphics.Color.TRANSPARENT,android.graphics.Color.TRANSPARENT,androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_OUTLINE,android.graphics.Color.BLACK,null))
            }'''),
])
edit('MainActivity.kt',[
 ('BrowserExtendedPanel()','BrowserExtendedPanel()\n                ToolbarSettingsPanel()'),
 ('MediaExtendedPanel()','MediaExtendedPanel()\n                MediaQualityPanel()'),
 ('"Media Player" -> Text("Playback controls are available in the player. Global playback defaults are not yet available.")','"Media Player" -> { SubtitleSettingsPanel();Text("Additional playback defaults are planned.") }'),
])
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text().replace('versionCode = 23','versionCode = 24').replace('versionName = "0.9.9"','versionName = "0.9.9.1"').replace('applicationId = "tech.ddowloader.tech"','applicationId = "tech.ddowloader.www"');p.write_text(s)
