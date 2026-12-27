"""Apply Android phase one on top of the verified 1.0.2 browser integration."""
from pathlib import Path
import shutil

root = next(Path("source").rglob("MainActivity.kt")).parent
project = next(Path("source").rglob("app/build.gradle.kts")).parent.parent

def edit(path, pairs):
    text = path.read_text()
    for before, after in pairs:
        assert text.count(before) == 1, f"{path.name}: unexpected baseline {before[:100]!r}"
        text = text.replace(before, after, 1)
    path.write_text(text)

edit(root / "MainActivity.kt", [
    ("private val sharedBrowserLink = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)",
     "private val sharedBrowserLink = kotlinx.coroutines.flow.MutableStateFlow<List<String>>(emptyList())"),
    ("sharedBrowserLink.value = draft",
     """val before = sharedBrowserLink.value
            val after = BrowserIntakePhase1.enqueue(before, draft)
            if (before == after && draft !in before) {
                android.widget.Toast.makeText(this, "Too many pending links. Finish the open downloads first.", android.widget.Toast.LENGTH_LONG).show()
            } else sharedBrowserLink.value = after"""),
    ('outState.putString("dd_pending_browser_share", sharedBrowserLink.value)',
     'outState.putStringArrayList("dd_pending_browser_shares", ArrayList(sharedBrowserLink.value))'),
    ('sharedBrowserLink.value = savedInstanceState.getString("dd_pending_browser_share")?.let(BrowserShare102::validLink)',
     'sharedBrowserLink.value = BrowserIntakePhase1.restore(savedInstanceState.getStringArrayList("dd_pending_browser_shares"))'),
    ('var showStartup by remember { mutableStateOf(savedInstanceState==null && sharedBrowserLink.value==null) }',
     '''val pendingDuringStartup by sharedBrowserLink.collectAsState()
            var showStartup by remember { mutableStateOf(savedInstanceState==null && sharedBrowserLink.value.isEmpty()) }
            LaunchedEffect(pendingDuringStartup) { if (pendingDuringStartup.isNotEmpty()) showStartup = false }'''),
    ('DDownloader(sharedBrowserLink: kotlinx.coroutines.flow.MutableStateFlow<String?>)',
     'DDownloader(sharedBrowserLink: kotlinx.coroutines.flow.MutableStateFlow<List<String>>)'),
    ('''val incomingBrowserLink by sharedBrowserLink.collectAsState()
    LaunchedEffect(incomingBrowserLink, addMode) {
        val link = incomingBrowserLink
        if (link != null && addMode == null) {
            page = Page.Downloads
            downloadTab = 0
            urls = link
            addMode = "Browser download"
            sharedBrowserLink.compareAndSet(link, null)
        }
    }''',
     '''val incomingBrowserLink by sharedBrowserLink.collectAsState()
    LaunchedEffect(incomingBrowserLink, addMode) {
        val link = incomingBrowserLink.firstOrNull()
        if (link != null && (addMode == null || (addMode == "Browser download" && urls == link))) {
            if (sharedBrowserLink.compareAndSet(incomingBrowserLink, incomingBrowserLink.drop(1)) && addMode == null) {
                page = Page.Downloads
                downloadTab = 0
                urls = link
                addMode = "Browser download"
            }
        }
    }'''),
    ('LaunchedEffect(widgetRequest){if(widgetRequest>0){', 'LaunchedEffect(widgetRequest,addMode){if(widgetRequest>0&&addMode==null){'),
])
edit(root / "AdvancedDownloadEditor.kt", [
    ('var metadata by remember{mutableStateOf<SheetMetadata?>(null)}',
     '''var metadata by remember{mutableStateOf<SheetMetadata?>(null)}
    var checkedTarget by remember{mutableStateOf("")}
    var checkedRefresh by remember{mutableIntStateOf(-1)}
    var acknowledgeFailure by remember{mutableStateOf(false)}'''),
    ('''metadata=null;checking=false
        if(target.isNotBlank()){
            checking=true
            delay(650)''',
     '''metadata=null;checking=false;checkedTarget="";checkedRefresh=-1;acknowledgeFailure=false
        if(target.isNotBlank()){
            checking=true
            if(mode!="Browser download")delay(350)'''),
    ('''metadata=result
            if(!manualName''',
     '''metadata=result
            checkedTarget=target
            checkedRefresh=refresh
            if(!manualName'''),
    ('val pageAllowed=metadata?.page!=true||name.endsWith(".html",true)||name.endsWith(".htm",true)',
     '''val checkedCurrentLink=metadata!=null&&checkedTarget==target&&checkedRefresh==refresh
    val explicitHtml=manualName&&(name.endsWith(".html",true)||name.endsWith(".htm",true))
    val pageAllowed=metadata?.page!=true||explicitHtml
    val canConfirm=batch||BrowserIntakePhase1.canConfirm(
        checkedCurrentLink,metadata?.page==true,explicitHtml,
        metadata?.error?.isNotBlank()==true,acknowledgeFailure)'''),
    ('val valid=validLinks&&pageAllowed&&', 'val valid=validLinks&&pageAllowed&&canConfirm&&'),
    ('}else if(checking){', '}else if(target.isNotBlank()&&!checkedCurrentLink){'),
    ('Text("Checking link…",style=MaterialTheme.typography.bodySmall)',
     'Text("Checking file details…",style=MaterialTheme.typography.bodySmall)'),
    ('Text("Download page detected",style=MaterialTheme.typography.titleSmall)', 'Text("Webpage, not a direct file",style=MaterialTheme.typography.titleSmall)'),
    ('Text("Open the page to select the file.",style=MaterialTheme.typography.bodySmall)',
     'Text("Choose the actual file link in your browser, or explicitly save this page as HTML.",style=MaterialTheme.typography.bodySmall)'),
    ('{Text("Open in Browser")}', '{Text("Open in DDownloader Browser")}'),
    ('TextButton(onClick={name="webpage.html";manualName=true}){Text("Save webpage instead")}',
     '''TextButton(onClick={name="webpage.html";manualName=true}){Text("Save webpage instead")}
                                if(mode=="Browser download")TextButton(onClick=onDismiss){Text("Close download")}'''),
    ('''TextButton(onClick={refresh++}){Text("Retry check")}
                        }''',
     '''TextButton(onClick={refresh++;acknowledgeFailure=false}){Text("Retry check")}
                        }
                        if(m?.error?.isNotBlank()==true){
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Checkbox(checked=acknowledgeFailure,onCheckedChange={acknowledgeFailure=it})
                                Text("Continue with this unverified link",style=MaterialTheme.typography.bodySmall)
                            }
                        }'''),
    ('if(validLinks&&pageAllowed&&!valid)Text("Check filename or advanced options."',
     'if(validLinks&&pageAllowed&&canConfirm&&!valid)Text("Check filename or advanced options."'),
    ('Text(if(delayText.toLongOrNull()?.let{it>0}==true)"Schedule" else "Download")',
     'Text(if(delayText.toLongOrNull()?.let{it>0}==true)"Schedule" else "Start")'),
    ('c.connectTimeout=8000;c.readTimeout=8000', 'c.connectTimeout=4000;c.readTimeout=4000'),
    ('urls=value;metadata=null;manualName=false;name="";message=""', 'urls=value;metadata=null;refresh++;manualName=false;name="";message=""'),
    ('urls=it;metadata=null;manualName=false;name="";message=""', 'urls=it;metadata=null;refresh++;manualName=false;name="";message=""'),
    ('urls="";metadata=null;manualName=false;name="";message=""', 'urls="";metadata=null;refresh++;manualName=false;name="";message=""'),
    ('return code to SheetMetadata(ResponseIdentity.suggestedName(c.getHeaderField("Content-Disposition"),c.url,type),type,size,ResponseIdentity.isPage(type))',
     'return code to SheetMetadata(ResponseIdentity.suggestedName(c.getHeaderField("Content-Disposition"),c.url,type),type,size,ResponseIdentity.isPage(type),if(type.isBlank())"The server did not identify the file type." else "")'),
])
shutil.copyfile("patches/BrowserIntakePhase1.kt", root / "BrowserIntakePhase1.kt")
test = project / "app/src/test/java/com/ddownloader/app/BrowserIntakePhase1Test.kt"
test.parent.mkdir(parents=True,exist_ok=True)
shutil.copyfile("tests/BrowserIntakePhase1Test.kt", test)
shutil.copyfile("tests/BrowserProbePhase1Test.kt", test.parent / "BrowserProbePhase1Test.kt")
print("Phase 1 source applied. Android assembly/unit tests/lint still required.")
