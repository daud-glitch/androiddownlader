from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
def edit(file,old,new):
 p=root/file;s=p.read_text();assert old in s,(file,old[:140]);p.write_text(s.replace(old,new,1))
# Give downloads their own bounded lazy scrolling container; other pages retain their existing scroll.
p=root/'MainActivity.kt';s=p.read_text()
s=s.replace('import androidx.compose.foundation.verticalScroll','import androidx.compose.foundation.verticalScroll\nimport androidx.compose.foundation.lazy.LazyColumn\nimport androidx.compose.foundation.lazy.items',1)
a='            else Box(Modifier.fillMaxSize().padding(padding),contentAlignment=Alignment.TopCenter)'
assert a in s
s=s.replace(a,'''            else if(page==Page.Downloads) Box(Modifier.fillMaxSize().padding(padding),contentAlignment=Alignment.TopCenter){
                DownloadsScreen(tasks,settings.wifi,downloadTab,query,Modifier.widthIn(max=900.dp).fillMaxSize()){downloadTab=it}
            }
'''+a,1)
import re
s,n=re.subn(r'Page\.Downloads -> DownloadsScreen\(tasks, settings\.wifi, downloadTab, query\) \{ downloadTab = it \}', 'Page.Downloads -> Unit',s,count=1)
assert n==1
a='selected:Int, query:String, onSelect:(Int)->Unit)'
assert a in s
s=s.replace(a,'selected:Int, query:String, modifier:Modifier=Modifier, onSelect:(Int)->Unit)',1)
i=s.index('@Composable private fun DownloadsScreen(')
j=s.index('@Composable private fun SettingsScreen(',i)
section=s[i:j]
# Wrap existing filters, sorting and optional engine overview in a lazy header; retain torrent panel as a single scrollable item.
a=section.index('    CompactTransferSummary(tasks)')
b=section.index('    val filtered = remember(',a)
head=section[a:b]
# Move state declarations out of lazy item scope so they survive item recycling.
head=head.replace('    var overview by remember { mutableStateOf(false) }\n','').replace('    var order by rememberSaveable { mutableStateOf("Default") }\n','').replace('    var sorting by remember { mutableStateOf(false) }\n','')
head=head.replace('    if(selected == 6) { TorrentPanel(wifiOnly); return }','')
assert 'TorrentPanel(wifiOnly); return' not in head
# Keep tabs in the header but hoist their definition for filtered results.
tabs=re.search(r'    val tabs = listOf\([^\n]+\)\n',head)
assert tabs
head=head.replace(tabs.group(0),'')
tail=section[b:]
# Extract complete remember expression up to the empty state; preserve filter and sorting rules.
m=re.search(r'\n    \}',tail)
assert m
filtered=tail[:m.end()]
prefix=section[:a]
section=prefix+tabs.group(0)+'''    var overview by rememberSaveable { mutableStateOf(false) }
    var order by rememberSaveable { mutableStateOf("Default") }
    var sorting by remember { mutableStateOf(false) }
'''+filtered+'''
    val wide=androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp>=840
    val rows=remember(filtered,wide){filtered.chunked(if(wide)2 else 1)}
    LazyColumn(modifier,contentPadding=PaddingValues(start=16.dp,end=16.dp,top=12.dp,bottom=96.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
        item(key="header"){
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
'''+head+'''
            }
        }
        if(selected==6)item(key="torrent"){TorrentPanel(wifiOnly)}
        else if(filtered.isEmpty())item(key="empty"){EmptyModule(Icons.Default.Download,"No ${tabs[selected].lowercase()} downloads","Use + to add a download or change filters.")}
        else items(rows,key={row->"transfer-"+row.first().id}){row->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                row.forEach{t->Box(Modifier.weight(1f)){key(t.id){TransferCard(t)}}}
                if(wide&&row.size==1)Spacer(Modifier.weight(1f))
            }
        }
    }
}
'''
s=s[:i]+section+s[j:]
# Memoize theme scheme rather than reallocating on every progress tick.
a='val colors = if (dark) darkColorScheme'
assert a in s
s=s.replace(a,'val colors = remember(dark,settings.theme) { if (dark) darkColorScheme',1)
a='background = Color(0xFFF5F6FC))'
assert a in s
s=s.replace(a,a+' }',1)
# Defer browser state initialization until first browser visit, keeping the same instance for the activity.
a='val browser = remember { BrowserState(context) }\n    DisposableEffect(browser) { onDispose { browser.close() } }'
assert a in s
s=s.replace(a,'''val browserHolder=remember(context){lazy(LazyThreadSafetyMode.NONE){BrowserState(context)}}
    DisposableEffect(browserHolder){onDispose{if(browserHolder.isInitialized())browserHolder.value.close()}}
''',1)
s=s.replace('BrowserScreen(browser,','BrowserScreen(browserHolder.value,',1)
p.write_text(s)
# Pause retained WebViews when hidden and resume only the currently visible view.
p=root/'Browser.kt';s=p.read_text()
a='    val tab = state.active ?: return'
assert a in s
s=s.replace(a,a+'''
    DisposableEffect(tab.id){
        onDispose{tab.view?.onPause()}
    }
''',1)
a='(tab.view ?: createBrowser(ctx,tab,state)).also { (it.parent as? ViewGroup)?.removeView(it) }'
assert a in s
s=s.replace(a,'(tab.view ?: createBrowser(ctx,tab,state)).also { (it.parent as? ViewGroup)?.removeView(it);it.onResume() }',1)
# Use application context for saved browser metadata and avoid keeping more than two live views.
a='fun select(tab: BrowserTab) { selected = tab.id; saveTabs() }'
assert a in s
s=s.replace(a,'''fun select(tab: BrowserTab) {
        selected=tab.id
        val retained=tabs.filter{it.id!=tab.id&&it.view!=null}
        retained.dropLast(1).forEach(::dispose)
        saveTabs()
    }''',1)
p.write_text(s)
# Network eligibility invokes Android services; cache only that expensive part for at most one second.
# Active-state checks and coroutine cancellation still occur on each buffer.
p=root/'HttpEngine.kt';s=p.read_text()
a='    private fun checkNetwork(t:Transfer){ require(Transfers.tasks.value.any{it.id==t.id && it.state=="Active"} && transferEligible(context,t)){"Waiting for network or charging condition"} }'
assert a in s
s=s.replace(a,'''    private var eligibilityAt=Long.MIN_VALUE
    private var eligibilityId=""
    private var eligibility=false
    @Synchronized private fun networkAllowed(t:Transfer):Boolean{
        val now=android.os.SystemClock.elapsedRealtime()
        if(eligibilityId!=t.id||eligibilityAt==Long.MIN_VALUE||now-eligibilityAt>=1000L){
            eligibility=transferEligible(context,t)
            eligibilityAt=now;eligibilityId=t.id
        }
        return eligibility
    }
    private fun checkNetwork(t:Transfer){require(Transfers.tasks.value.any{it.id==t.id&&it.state=="Active"}&&networkAllowed(t)){"Waiting for network or charging condition"}}
''',1)
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 38' in s;p.write_text(s.replace('versionCode = 38','versionCode = 39').replace('versionName = "0.9.15.5"','versionName = "0.9.15.6"'))
