from pathlib import Path
import shutil
root=next(Path("source").rglob("MainActivity.kt")).parent
def edit(name,changes):
    p=root/name
    s=p.read_text()
    for old,new in changes:
        assert s.count(old)==1,(name,old[:120],s.count(old))
        s=s.replace(old,new,1)
    p.write_text(s)
edit("HttpEngine.kt", [
 ('    private var httpNetworkAllowed=false','    private var httpNetworkAllowed=false\n    private var httpNetworkTask=""'),
 ('now-httpNetworkAt>=250L||httpNetworkSnapshot!=network','now-httpNetworkAt>=250L||httpNetworkSnapshot!=network||httpNetworkTask!=t.id'),
 ('            httpNetworkAt=now','            httpNetworkAt=now;httpNetworkTask=t.id'),
 ('''    private fun httpConnection(t:Transfer,network:android.net.Network,range:String?=null,validator:String=""):HttpURLConnection {
        checkHttpNetwork(t,network)
        return (network.openConnection(URL(t.url)) as HttpURLConnection).apply{
            connectTimeout=ExtraPrefs.int(context,"connect",15,5,120)*1000
            readTimeout=ExtraPrefs.int(context,"read",15,5,120)*1000
            instanceFollowRedirects=true
            setRequestProperty("Accept-Encoding","identity")
            range?.let{setRequestProperty("Range",it)}
            if(validator.isNotEmpty())setRequestProperty("If-Range",validator)
        }
    }''','''    private fun httpConnection(t:Transfer,network:android.net.Network,range:String?=null,validator:String="",expectedSource:String=""):HttpURLConnection {
        var target=FinalRulesPhase7.endpoint(t.url)?:throw IllegalArgumentException("Use a valid HTTP or HTTPS file URL")
        val visited=mutableSetOf<String>()
        for(hop in 0..FinalRulesPhase7.MAX_REDIRECTS){
            checkHttpNetwork(t,network)
            require(visited.add(target)){"Download redirect loop"}
            val c=(network.openConnection(URL(target)) as HttpURLConnection).apply{
                connectTimeout=ExtraPrefs.int(context,"connect",15,5,120)*1000
                readTimeout=ExtraPrefs.int(context,"read",15,5,120)*1000
                instanceFollowRedirects=false
                setRequestProperty("Accept-Encoding","identity")
                range?.let{setRequestProperty("Range",it)}
                // Do not disclose a resource validator to a redirect intermediary.
                if(validator.isNotEmpty()&&expectedSource==FinalRulesPhase7.sourceKey(target))setRequestProperty("If-Range",validator)
            }
            try{
                val status=c.responseCode
                checkHttpNetwork(t,network)
                if(!FinalRulesPhase7.isRedirect(status)){
                    require(expectedSource.isEmpty()||FinalRulesPhase7.sourceKey(target)==expectedSource){"Download source changed; retry to verify again"}
                    return c
                }
                require(hop<FinalRulesPhase7.MAX_REDIRECTS){"Too many download redirects"}
                target=FinalRulesPhase7.redirect(target,c.getHeaderField("Location"))?:throw IllegalArgumentException("Unsafe or invalid download redirect")
            }catch(e:Exception){c.disconnect();throw e}
            c.disconnect()
        }
        error("Too many download redirects")
    }'''),
 ('        val resumable:Boolean\n        try{','        val resumable:Boolean\n        val sourceKey:String\n        try{'),
 ('            total=HttpPlanPhase4.probeTotal(status,probe.getHeaderField("Content-Range"),probe.contentLengthLong)',
  '            require(FinalRulesPhase7.identityEncoding(probe.getHeaderField("Content-Encoding"))){"Server returned unsupported content encoding"}\n            sourceKey=FinalRulesPhase7.sourceKey(probe.url.toString())\n            total=HttpPlanPhase4.probeTotal(status,probe.getHeaderField("Content-Range"),probe.contentLengthLong)'),
 ('        val count=HttpPlanPhase4.count(total,validator,resumable,t.connections,oldLayout)\n        val layout=HttpPlanPhase4.layout(total,validator,count)',
  '        val layoutTag=FinalRulesPhase7.layoutTag(validator,sourceKey)\n        val count=HttpPlanPhase4.count(total,layoutTag,resumable,t.connections,oldLayout)\n        val layout=HttpPlanPhase4.layout(total,layoutTag,count)'),
 ('val conn=httpConnection(t,network,if(resumable)"bytes=${segment.start+offset}-${segment.end}"else null,validator)',
  'val conn=httpConnection(t,network,if(resumable)"bytes=${segment.start+offset}-${segment.end}"else null,validator,if(resumable)sourceKey else "")'),
 ('                        if(status!=200&&status!=206)throw HttpStatusPhase4(status)',
  '                        if(status!=200&&status!=206)throw HttpStatusPhase4(status)\n                        require(FinalRulesPhase7.identityEncoding(conn.getHeaderField("Content-Encoding"))){"Server returned unsupported content encoding"}'),
])
edit("Browser.kt",[
 ('    var view: WebView? = null','    var view: WebView? = null\n    var rendererLost by mutableStateOf(false)'),
 ('fun navigate(tab: BrowserTab, raw: String) { val url = addressUrl(context,raw); tab.url = url; tab.error = ""; tab.view?.loadUrl(url); saveTabs() }',
  'fun navigate(tab: BrowserTab, raw: String) { val url = addressUrl(context,raw); tab.url = url; tab.error = ""; tab.rendererLost=false; tab.view?.loadUrl(url); saveTabs() }'),
 ('    fun closeOthers() {','''    fun rendererGone(tab:BrowserTab,view:WebView){
        if(tab.view===view){
            tab.view=null;tab.canBack=false;tab.canForward=false;tab.progress=100
            tab.error="Browser page stopped. Tap Retry to reload it.";tab.rendererLost=true
        }
        (view.parent as? ViewGroup)?.removeView(view)
        view.destroy()
    }
    fun retry(tab:BrowserTab){tab.error="";if(tab.rendererLost)tab.rendererLost=false else tab.view?.reload()}
    fun closeOthers() {'''),
 ('        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: android.net.http.SslError) { handler.cancel(); tab.error = "Secure connection failed" }',
  '''        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: android.net.http.SslError) { handler.cancel(); tab.error = "Secure connection failed" }
        override fun onRenderProcessGone(view:WebView,detail:RenderProcessGoneDetail):Boolean {
            state.rendererGone(tab,view)
            return true
        }'''),
 ('TextButton(onClick={tab.error="";tab.view?.reload()}){Text("Retry")}', 'TextButton(onClick={state.retry(tab)}){Text("Retry")}'),
 ('Box(Modifier.weight(1f).fillMaxWidth()) { key(tab.id) { AndroidView(', 'Box(Modifier.weight(1f).fillMaxWidth()) { if(!tab.rendererLost)key(tab.id) { AndroidView('),
 ('else tab.view?.reload()}){Icon(if(tab.progress<100)', 'else state.retry(tab)}){Icon(if(tab.progress<100)'),
])
edit("FileLibrary.kt",[
 ('    val finishedTorrents=torrents.filter{it.state=="Completed"}\n    suspend fun refresh(){',
  '''    // Stable snapshots exclude speed/progress updates on already completed transfers.
    val finishedTorrents=torrents.filter{it.state=="Completed"}.map{t->t.id to t.selected.orEmpty().mapNotNull{t.files.getOrNull(it)}}
    var scanGeneration by remember{mutableLongStateOf(0L)}
    suspend fun refresh(){
        val generation=++scanGeneration'''),
 ('            FileLibrary.list(c).forEach{f->files+=FileEntry102(f,f.name,"Library",f.length(),f.lastModified())}',
  '            FileLibrary.list(c).forEach{f->ensureActive();files+=FileEntry102(f,f.name,"Library",f.length(),f.lastModified())}'),
 ('            completed.forEach{(id,name)->\n                val f=', '            completed.forEach{(id,name)->\n                ensureActive()\n                val f='),
 ('''            finishedTorrents.forEach{t->
                val dir=File(TorrentStore.dir(t.id),"data")
                t.selected.orEmpty().forEach{idx->t.files.getOrNull(idx)?.let{name->
                    val f=File(dir,name)
                    if(f.isFile&&runCatching{f.canonicalPath.startsWith(dir.canonicalPath+File.separator)}.getOrDefault(false))
                        files+=FileEntry102(f,f.name,"Torrents",f.length(),f.lastModified())
                }}
            }''','''            finishedTorrents.forEach{(id,names)->
                ensureActive()
                val dir=File(TorrentStore.dir(id),"data")
                val canonical=runCatching{dir.canonicalPath+File.separator}.getOrNull()
                names.forEach{name->
                    ensureActive()
                    val f=File(dir,name)
                    if(canonical!=null&&f.isFile&&runCatching{f.canonicalPath.startsWith(canonical)}.getOrDefault(false))
                        files+=FileEntry102(f,f.name,"Torrents",f.length(),f.lastModified())
                }
            }'''),
 ('        entries=result.first;available=result.second;selection=selection.intersect(entries.map{it.key}.toSet());loading=false',
  '        if(FinalRulesPhase7.latestScan(generation,scanGeneration)){entries=result.first;available=result.second;selection=selection.intersect(entries.map{it.key}.toSet());loading=false}'),
])
shutil.copyfile("patches/FinalRulesPhase7.kt",root/"FinalRulesPhase7.kt")
test=root.parents[3].parent/"test/java/com/ddownloader/app"
test.mkdir(parents=True,exist_ok=True)
shutil.copyfile("tests/FinalRulesPhase7Test.kt",test/"FinalRulesPhase7Test.kt")
print("Final phase overlay applied:",root)
