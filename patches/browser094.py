from pathlib import Path
root=next(Path('source').rglob('Browser.kt')).parent
p=root/'Browser.kt'
s=p.read_text()
def replace(a,b):
    global s
    assert a in s, a
    s=s.replace(a,b,1)
replace('private fun addressUrl(raw: String): String {','private fun addressUrl(context: Context, raw: String): String {')
replace('?: "https://www.google.com/search?q='+'$'+'{Uri.encode(s)}"','?: BrowserOptions.search(context,s)')
replace('internal class BrowserState(context: Context)', 'internal class BrowserState(private val context: Context)')
replace('BrowserTab(initial = HOME)', 'BrowserTab(initial = BrowserOptions.home(context))')
replace('fun add(url: String = HOME)', 'fun add(url: String = BrowserOptions.home(context))')
replace('val url = addressUrl(raw)', 'val url = addressUrl(context,raw)')
replace('    fun close() { saveTabs(); tabs.forEach(::dispose) }','''    fun closeOthers() { tabs.filter { it.id != selected }.toList().forEach(::remove) }
    fun duplicate() { active?.let { add(it.url) } }
    fun home(tab: BrowserTab) { navigate(tab,BrowserOptions.home(context)) }
    fun close() { saveTabs(); tabs.forEach(::dispose) }''')
replace('    val tab = state.active ?: return','''    val tab = state.active ?: return
    var findOpen by remember(tab.id) { mutableStateOf(false) }
    var findText by remember(tab.id) { mutableStateOf("") }
    var filter by remember(tab.id,tab.url) { mutableStateOf("All") }''')
replace('                DropdownMenuItem(text={Text("Bookmarks")}', '''                DropdownMenuItem(text={Text("Duplicate tab")},onClick={state.duplicate();menu=false},enabled=state.tabs.size<8)
                DropdownMenuItem(text={Text("Close other tabs")},onClick={state.closeOthers();menu=false},enabled=state.tabs.size>1)
                DropdownMenuItem(text={Text("Find in page")},onClick={findOpen=true;menu=false})
                DropdownMenuItem(text={Text("Stop loading")},onClick={tab.view?.stopLoading();menu=false})
                DropdownMenuItem(text={Text("Bookmarks")}''')
replace('        if(tab.progress<100)', '''        if(findOpen) Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){
            OutlinedTextField(findText,{findText=it;tab.view?.findAllAsync(it)},singleLine=true,label={Text("Find in page")},modifier=Modifier.weight(1f))
            TextButton(onClick={tab.view?.findNext(false)}){Text("Prev")}
            TextButton(onClick={tab.view?.findNext(true)}){Text("Next")}
            IconButton(onClick={findOpen=false;tab.view?.clearMatches()}){Icon(Icons.Default.Close,"Close find")}
        }
        if(tab.progress<100)''')
replace('state.navigate(tab,HOME)','state.home(tab)')
replace('        if(urls.isEmpty()) Text("No supported direct media links found.")','''        if(urls.isEmpty()) Text("No supported direct media links found.")
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
            listOf("All","Video","Audio","Stream").forEach { kind -> FilterChip(selected=filter==kind,onClick={filter=kind},label={Text(kind)}) }
        }''')
replace('items(urls) { url ->','items(urls.filter { BrowserOptions.matches(it,filter) }) { url ->')
p.write_text(s)
p=root/'MainActivity.kt'
s=p.read_text().replace('text zoom image loading','text zoom image loading homepage search engine')
s=s.replace('ExtraToggle("Load website images","images",true)','ExtraToggle("Load website images","images",true)\n                BrowserOptionsPanel()')
s=s.replace('DDownloader 0.9.2','DDownloader 0.9.4')
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'))
s=p.read_text().replace('versionCode = 14','versionCode = 15').replace('versionName = "0.9.3"','versionName = "0.9.4"')
p.write_text(s)
