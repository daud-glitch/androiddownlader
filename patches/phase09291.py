from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'ResponseIdentity.kt';s=p.read_text()
a='        if(ext!=null&&!name.endsWith("."+ext,true)){'
b='        if(name.length>120)'
i=s.index(a);j=s.index(b,i)
s=s[:i]+'''        // Server filename wins; MIME is a fallback, not an extension whitelist.
        if(ext!=null && !name.contains('.'))name+="."+ext
'''+s[j:]
# Keep text mismatch protection only for known binary types; scripts, config, logs and arbitrary extensions are valid.
i=s.index('        require(m!="text/plain"');j=s.index('\n',i)
s=s[:i]+'''        val binary=setOf("mp4","webm","mp3","m4a","zip","7z","rar","exe","msi","apk","pdf","png","jpg","jpeg","iso","docx","xlsx","pptx")
        require(m!="text/plain"||name.substringAfterLast('.',"").lowercase(Locale.ROOT) !in binary||disposition.orEmpty().startsWith("attachment",true)){"Text response received instead of expected binary file."}'''+s[j:]
p.write_text(s)
p=root/'SmartLinks.kt';s=p.read_text()
a='    private val formats='
i=s.index(a);j=s.index('\n',i)
s=s[:i]+'''    private val pages=setOf("html","htm","php","asp","aspx","jsp","cgi","shtml","css","js")
    private fun plausible(u:URI):Boolean{
        val tail=u.path.orEmpty().substringAfterLast('/')
        val ext=tail.substringAfterLast('.',"").lowercase()
        return ext.matches(Regex("[a-z0-9]{1,16}"))&&ext !in pages ||
            tail.lowercase() in setOf("download","getfile","attachment") ||
            u.rawQuery.orEmpty().split('&').any{it.substringBefore('=').lowercase() in setOf("file","filename","download","attachment")}
    }'''+s[j:]
s=s.replace("""u.path.orEmpty().substringAfterLast('.',"").lowercase() in formats""",'plausible(u)')
p.write_text(s)
# Explicit webpage handoff; no guessing CDN URLs or bypassing website restrictions.
p=root/'AdvancedDownloadEditor.kt';s=p.read_text()
a='onDismiss:()->Unit,\n    onSubmit:'
assert a in s
s=s.replace(a,'onDismiss:()->Unit,onOpenPage:(String)->Unit,\n    onSubmit:',1)
a='if(m.page)Text("Use the actual file link from Browser, or enter an .html filename to save the webpage.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)'
assert a in s
s=s.replace(a,'''if(m.page){
                                    Text("This is a download page, not the file itself. Open the page and use its download button.",style=MaterialTheme.typography.bodySmall)
                                    Button(onClick={onOpenPage(target)},modifier=Modifier.fillMaxWidth()){Text("Open download page")}
                                    TextButton(onClick={name="webpage.html";manualName=true}){Text("Save webpage instead")}
                                }''',1)
s=s.replace('if(!valid)Text("Enter a valid link and valid transfer options.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)','if(!valid)Text(if(!validLinks)"Enter a valid HTTP or HTTPS URL." else if(!pageAllowed)"Open the download page above to select the actual file." else "Check filename, checksum or transfer options.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)')
s=s.replace('SettingsSlider("Connections","Parallel connections for this transfer.",connections,1,32){connections=it}','PresetNumber026("Connections","connections",connections,defaults.connections,1,32){connections=it}')
p.write_text(s)
p=root/'MainActivity.kt';s=p.read_text()
# Inject callback as first argument, retaining existing named and positional arguments.
a='AdvancedDownloadEditor('
assert s.count(a)==1
s=s.replace(a,a+'{url->addMode=null;page=Page.Browser;val b=browserHolder.value;b.active?.let{b.navigate(it,url)}},',1)
p2=root/'AdvancedDownloadEditor.kt';t=p2.read_text()
t=t.replace('AdvancedDownloadEditor(mode:String','AdvancedDownloadEditor(onOpenPage:(String)->Unit,mode:String',1).replace('onDismiss:()->Unit,onOpenPage:(String)->Unit,','onDismiss:()->Unit,',1)
p2.write_text(t)
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 53' in s;p.write_text(s.replace('versionCode = 53','versionCode = 54').replace('versionName = "0.9.29"','versionName = "0.9.29.1"'))
test=p.parent/'src/test/java/com/ddownloader/app/Link0291Test.kt'
test.write_text('''package com.ddownloader.app
import org.junit.Test
import org.junit.Assert.*
import java.net.URL
class Link0291Test{
 @Test fun arbitraryExtensions(){
  assertEquals("package.custom",ResponseIdentity.suggestedName("attachment; filename=package.custom",URL("https://example.org/get"),"application/octet-stream"))
  assertEquals("config.yaml",ResponseIdentity.suggestedName(null,URL("https://example.org/config.yaml"),"text/plain"))
  ResponseIdentity.validate("text/plain","config.yaml",null)
  assertEquals("data",ResponseIdentity.suggestedName(null,URL("https://example.org/data"),"application/octet-stream"))
 }
 @Test fun candidates(){
  val base="https://example.org/"
  assertEquals(listOf(base+"setup.exe",base+"app.apk",base+"disk.iso",base+"download?id=4"),SmartLinks.candidates(base,listOf("setup.exe","app.apk","disk.iso","download?id=4","index.html")))
 }
}
''')
