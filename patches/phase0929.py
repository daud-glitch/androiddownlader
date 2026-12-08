from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
def edit(file,a,b):
 p=root/file;s=p.read_text();assert a in s,(file,a[:120]);p.write_text(s.replace(a,b,1))
# Backups must preserve boolean animation preference rather than treating it as integer.
p=root/'SettingsArchive.kt';s=p.read_text()
s=s.replace('private val boolKeys=("','private val boolKeys=("ui_animation ',1)
s=s.replace('"Storage" to "file_grid file_descending category_folders storage_reserve"','"Storage" to "file_grid file_descending category_folders storage_reserve library_thumbnails"')
# Merge allowed preferences rather than wiping local keys excluded from the backup schema.
s=s.replace('val editor=prefs(c,"extra_settings").edit().clear()','val editor=prefs(c,"extra_settings").edit()\n        prefs(c,"extra_settings").all.forEach{(k,v)->if(v!=null&&validExtra(k,v))editor.remove(k)}')
p.write_text(s)
# Retain document formats served with generic MIME and prevent unexpected webpage masquerading as binary.
p=root/'ResponseIdentity.kt';s=p.read_text()
s=s.replace('    fun validate(type:String?,name:String,disposition:String?){','''    fun looksLikeHtml(bytes:ByteArray):Boolean{
        val prefix=bytes.take(1024).toByteArray().toString(Charsets.UTF_8).trimStart('\\uFEFF',' ','\\t','\\r','\\n').lowercase(Locale.ROOT)
        return prefix.startsWith("<!doctype html")||prefix.startsWith("<html")||prefix.startsWith("<head>")||prefix.startsWith("<body>")
    }
    fun validatePrefix(bytes:ByteArray,name:String){
        require(!looksLikeHtml(bytes)||name.endsWith(".html",true)||name.endsWith(".htm",true)){"Web page received instead of expected file."}
    }
    fun validate(type:String?,name:String,disposition:String?){''')
p.write_text(s)
# Check finalized local bytes before success is persisted. This also covers servers with misleading MIME.
p=root/'DurableQueue.kt';s=p.read_text()
a='val jobContext=currentCoroutineContext();val hash=File(Transfers.directory(id),"completed.bin").inputStream()'
assert a in s
s=s.replace(a,'''val finalFile=File(Transfers.directory(id),"completed.bin")
            val prefix=finalFile.inputStream().use{input->val buffer=ByteArray(1024);val count=input.read(buffer);if(count>0)buffer.copyOf(count)else byteArrayOf()}
            ResponseIdentity.validatePrefix(prefix,Transfers.tasks.value.firstOrNull{it.id==id}?.name?:t.name)
            val jobContext=currentCoroutineContext();val hash=File(Transfers.directory(id),"completed.bin").inputStream()''',1)
p.write_text(s)
# Keep active statistics batches bounded and avoid double-counting after partial SQL failure.
p=root/'Stats025.kt';s=p.read_text()
a='d.execSQL("INSERT OR IGNORE INTO daily(day) VALUES(?)",arrayOf<Any>(day))'
assert a in s
s=s.replace(a,'d.beginTransaction()\n            try{\n            '+a,1)
a='wifi=0;mobile=0;other=0;millis=0;peak=0\n            lastFlush='
assert a in s
s=s.replace(a,'d.setTransactionSuccessful()\n            }finally{d.endTransaction()}\n            wifi=0;mobile=0;other=0;millis=0;peak=0\n            lastFlush=',1)
p.write_text(s)
# Do not let an optional widget observer die due to an unavailable notification service.
p=root/'WidgetNotification024.kt';s=p.read_text().replace('Notification024.summary(app)\n                    refresh(app)','runCatching{Notification024.summary(app)}\n                    runCatching{refresh(app)}');p.write_text(s)
# Release candidate version; application identity and signing configuration unchanged.
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 52' in s;p.write_text(s.replace('versionCode = 52','versionCode = 53').replace('versionName = "0.9.28"','versionName = "0.9.29"'))
test=p.parent/'src/test/java/com/ddownloader/app/Release029Test.kt'
test.write_text('''package com.ddownloader.app
import org.junit.Test
import org.junit.Assert.*
class Release029Test{
 @Test fun disguisedHtml(){
  assertTrue(ResponseIdentity.looksLikeHtml("  <!DOCTYPE html><html>".toByteArray()))
  assertFalse(ResponseIdentity.looksLikeHtml("%PDF-1.7".toByteArray()))
  assertFalse(ResponseIdentity.looksLikeHtml(byteArrayOf(0,1,2,3)))
  assertThrows(IllegalArgumentException::class.java){ResponseIdentity.validatePrefix("<html>login".toByteArray(),"file.zip")}
  ResponseIdentity.validatePrefix("<html>saved page".toByteArray(),"page.html")
 }
 @Test fun profilesAndPressure(){
  assertEquals("Lite",PerformanceRules023.resolve(3,false,true).name)
  assertEquals("Custom",ProfileRules027.match(8,3,3,1))
 }
 @Test fun terminalSafety(){
  assertFalse(BulkRules022.eligible("Completed","cancel"))
  assertFalse(BulkRules022.eligible("Completed","retry"))
 }
}
''')
