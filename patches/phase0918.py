from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt';s=p.read_text()
a='hash, paused, priority ->'
assert a in s
s=s.replace(a,'hash, paused, priority, destination ->',1)
a='limit,hash,name,paused,priority)'
assert a in s
s=s.replace(a,'limit,hash,name,paused,priority,destination)',1)
p.write_text(s)
p=root/'Transfers.kt';s=p.read_text()
a='customName:String="", startPaused:Boolean=false, priority:Int=1)'
assert a in s
s=s.replace(a,'customName:String="", startPaused:Boolean=false, priority:Int=1, destinationOverride:String?=null)',1)
a='destination=DestinationPrefs.get(appContext)'
assert a in s
s=s.replace(a,'destination=destinationOverride?:DestinationPrefs.get(appContext)',1)
p.write_text(s)
p=root/'DestinationPrefs.kt';s=p.read_text()
s=s.replace('DocumentsContract.createDocument(resolver,parent,"application/octet-stream",t.name)','DocumentsContract.createDocument(resolver,parent,FileLibrary.mime(t.name),t.name)')
p.write_text(s)
(root/'AdvancedDownloadEditor.kt').write_text(Path('patches/SmartDownloadSheet.kt').read_text())
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 41' in s;p.write_text(s.replace('versionCode = 41','versionCode = 42').replace('versionName = "0.9.17"','versionName = "0.9.18"'))
test=p.parent/'src/test/java/com/ddownloader/app/Sheet018Test.kt'
test.write_text('''package com.ddownloader.app
import org.junit.Test
import org.junit.Assert.*
class Sheet018Test {
    @Test fun validLinks(){
        assertTrue(SheetRules.validUrl("https://example.org/file.pdf"))
        assertFalse(SheetRules.validUrl("https://user:pass@example.org/a"))
        assertFalse(SheetRules.validUrl("file:///tmp/test"))
        assertFalse(SheetRules.validUrl("https://"))
    }
    @Test fun filenameValidation(){
        assertTrue(SheetRules.validName("sample file.pdf"))
        assertTrue(SheetRules.validName(""))
        assertFalse(SheetRules.validName("../file.pdf"))
        assertFalse(SheetRules.validName(".."))
        assertFalse(SheetRules.validName("a".repeat(121)))
    }
}
''')
