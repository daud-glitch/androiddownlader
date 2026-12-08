from pathlib import Path
root=next(Path('source').rglob('Browser.kt')).parent
p=root/'Browser.kt';s=p.read_text()
a='    var siteOptions by remember(tab.id)'
assert a in s
s=s.replace(a,'''    var siteInfo by remember(tab.id){mutableStateOf(false)}
    var focusMode by remember{mutableStateOf(false)}
    var suggestionsOpen by remember(tab.id){mutableStateOf(false)}
    var detectedCount by remember(tab.id,tab.url){mutableStateOf<Int?>(null)}
'''+a,1)
a='    val addressBar: @Composable () -> Unit = {'
assert a in s
s=s.replace(a,'''    val suggestions=if(suggestionsOpen&&ExtraPrefs.bool(browserContext,"browser_history",true))BrowserRules020.suggestions(address,state.history,state.bookmarks)else emptyList()
    val addressBar: @Composable () -> Unit = {''',1)
a='OutlinedTextField(address,{address=it},modifier=Modifier.weight(1f),singleLine=true,shape=androidx.compose.foundation.shape.RoundedCornerShape(24.dp),label={Text("Search or enter URL")}'
assert a in s
s=s.replace(a,'''OutlinedTextField(address,{address=it;suggestionsOpen=true},modifier=Modifier.weight(1f),singleLine=true,shape=androidx.compose.foundation.shape.RoundedCornerShape(18.dp),placeholder={Text("Search or enter URL")},leadingIcon={IconButton(onClick={siteInfo=true}){Icon(Icons.Default.Info,"Website information")}}''',1)
s=s.replace('state.navigate(tab,address)','suggestionsOpen=false;state.navigate(tab,address)')
a='                DropdownMenuItem(text={Text("Site text size")}'
assert a in s
s=s.replace(a,'''                DropdownMenuItem(text={Text("Website information")},onClick={menu=false;siteInfo=true})
                DropdownMenuItem(text={Text(if(focusMode)"Exit focus mode" else "Focus mode")},onClick={menu=false;focusMode=!focusMode})
'''+a,1)
# Put detected file count on existing scan action, without continuously scanning pages.
s=s.replace('smartResults=links;smartBusy=false','smartResults=links;detectedCount=links.size;smartBusy=false')
a='        if(!bottom)addressBar()'
assert a in s
s=s.replace(a,'''        if(!bottom&&!focusMode)addressBar()
        if(!bottom&&!focusMode&&suggestions.isNotEmpty())Column(Modifier.fillMaxWidth().padding(horizontal=8.dp)){
            suggestions.forEach{url->TextButton(onClick={suggestionsOpen=false;state.navigate(tab,url)}){Text(url,maxLines=1)}}
        }
        if(focusMode)TextButton(onClick={focusMode=false}){Text("Exit focus mode")}
''',1)
s=s.replace('        if(bottom)addressBar()','''        if(bottom&&!focusMode&&suggestions.isNotEmpty())Column(Modifier.fillMaxWidth().padding(horizontal=8.dp)){
            suggestions.forEach{url->TextButton(onClick={suggestionsOpen=false;state.navigate(tab,url)}){Text(url,maxLines=1)}}
        }
        if(bottom&&!focusMode)addressBar()''',1)
s=s.replace('if(ExtraPrefs.bool(browserContext,"browser_toolbar",true)) Surface','if(!focusMode&&ExtraPrefs.bool(browserContext,"browser_toolbar",true)) Surface',1)
a='            SmallFloatingActionButton(onClick=scanMedia,modifier=Modifier.align(Alignment.BottomEnd).padding(16.dp)) { Icon(Icons.Default.Download,"Find downloadable media") }'
assert a in s
s=s.replace(a,'''            if(!focusMode)ExtendedFloatingActionButton(onClick={
                smartOpen=true;smartBusy=true;smartResults=emptyList()
                val view=tab.view
                if(view==null){smartBusy=false}else{SmartLinks.scan(view){links->smartResults=links;detectedCount=links.size;smartBusy=false}}
            },modifier=Modifier.align(Alignment.BottomEnd).padding(16.dp),icon={Icon(Icons.Default.Download,"Find downloadable files")},text={Text(detectedCount?.let{"Files ("+it+")"}?:"Find files")})
''',1)
# Replace the legacy panel in-place, retaining media variants and all download callbacks.
a='    panel?.let { kind ->'
assert a in s
i=s.index(a)
# Find the complete legacy panel block by brace balance, ignoring strings.
import re
depth=0;end=None
for m in re.finditer(r'"(?:\\.|[^"\\])*"|[{}]',s[i:]):
    token=m.group()
    if token=='{':depth+=1
    elif token=='}':
        depth-=1
        if depth==0:end=i+m.end();break
assert end is not None
s=s[:i]+'''    panel?.let{kind->
        if(kind=="Tabs")BrowserTabs020(state){panel=null}
        else BrowserLibrary020(state,kind,{url->state.navigate(tab,url)},{panel=null})
    }
    if(siteInfo)BrowserSiteInfo020(tab){siteInfo=false}
'''+s[end:]
# Consistent local UI icon accents on existing toolbar actions.
for name,color in [('ArrowBack','0xFF2563EB'),('ArrowForward','0xFF2563EB'),('Refresh','0xFF0D9488'),('Home','0xFF7C3AED'),('Download','0xFF059669')]:
    s=re.sub(r'Icon\(Icons.Default.'+name+r',("(?:Back|Forward|Reload|Home|Download URL)")\)',r'Icon(Icons.Default.'+name+r',\1,tint=if(LocalStyle019.current.monochrome)MaterialTheme.colorScheme.onSurface else androidx.compose.ui.graphics.Color('+color+'))',s)
p.write_text(s)
p=root/'BrowserExtended.kt';s=p.read_text()
s=s.replace('ExtraToggle("Save browsing history","browser_history",true)','ExtraToggle("Save browsing history","browser_history",true)\n    Text("Disabling history does not isolate cookies, website storage, saved tabs or network activity. It is not an incognito session.",style=MaterialTheme.typography.bodySmall)')
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 43' in s;p.write_text(s.replace('versionCode = 43','versionCode = 44').replace('versionName = "0.9.19"','versionName = "0.9.20"'))
test=p.parent/'src/test/java/com/ddownloader/app/Browser020Test.kt'
test.write_text('''package com.ddownloader.app
import org.junit.Test
import org.junit.Assert.*
class Browser020Test{
    @Test fun localSuggestions(){
        val a="https://example.org/notes"
        assertEquals(listOf(a),BrowserRules020.suggestions("NOTES",listOf(a),listOf(a)))
        assertTrue(BrowserRules020.suggestions("n",listOf(a),emptyList()).isEmpty())
        assertEquals(5,BrowserRules020.suggestions("example",(1..20).map{"https://example.org/"+it},emptyList()).size)
    }
    @Test fun websiteHost(){assertEquals("example.org",BrowserRules020.host("https://example.org/file.pdf"));assertEquals("",BrowserRules020.host("invalid"))}
}
''')
