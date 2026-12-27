from pathlib import Path
import shutil
root=next(Path("source").rglob("MainActivity.kt")).parent
def edit(name,changes):
    p=root/name;s=p.read_text()
    for old,new in changes:
        assert s.count(old)==1,(name,old[:110],s.count(old))
        s=s.replace(old,new,1)
    p.write_text(s)
edit("MainActivity.kt",[
 ('data class Settings(val theme: String = "Dark"', 'data class Settings(val theme: String = "Light"'),
 ('it[themeKey] ?: "Dark"', 'it[themeKey] ?: "Light"'),
 ('android.content.Intent.ACTION_VIEW -> BrowserLinkPhase2.fromDeepLink(incoming.dataString)', '''android.content.Intent.ACTION_VIEW -> {
                val raw=incoming.dataString
                val candidate=BrowserLinkPhase2.fromDeepLink(PolishSprintRules.originalLink(raw))
                if(PolishSprintRules.automatic(raw)&&candidate!=null&&!PolishSprintRules.accepted(candidate,CaptureFormatsSprint.selected(this))){
                    android.widget.Toast.makeText(this,"This format is not enabled for automatic handoff. Use browser or share manually.",android.widget.Toast.LENGTH_LONG).show()
                    incoming.action=null;incoming.data=null
                    return
                }
                candidate
            }'''),
])
edit("Settings102.kt",[
 ('queue speed profile wifi failover"', 'queue speed profile wifi failover file formats extension capture automatic browser handoff"'),
 ('            DownloadProfiles027(settings,onConnections)', '            SettingsGroup102("File capture"){CaptureFormatsPanel()}\n            DownloadProfiles027(settings,onConnections)'),
])
edit("FileLibrary.kt",[
 ('    fun list(c:Context):List<File> =', '''    // A receive stage resides on the same filesystem as its final private-library file.
    // Rename only our own hidden regular stage; no extra full-file copy on success.
    @Synchronized fun finalizeReceive(c:Context,stage:File,name:String,size:Long):File {
        val root=root(c).canonicalFile
        require(stage.canonicalFile.parentFile==root&&stage.isFile&&PolishSprintRules.validReceiveStage(stage.name)&&stage.length()==size){"Invalid receive stage"}
        val dest=File(root,LibraryRules.uniqueName(name){File(root,it).exists()})
        check(stage.renameTo(dest)){"Cannot finalize received file; retry when storage is available"}
        changed()
        return dest
    }
    fun list(c:Context):List<File> ='''),
])
edit("ConnectTransfers102.kt",[
 ('            cache.listFiles()?.filter{it.isFile&&it.name.startsWith("ddm-")&&it.name.endsWith(".part")&&it.lastModified()<oldest}?.forEach{it.delete()}',
  '''            cache.listFiles()?.filter{it.isFile&&it.name.startsWith("ddm-")&&it.name.endsWith(".part")&&it.lastModified()<oldest}?.forEach{it.delete()}
            FileLibrary.root(c).listFiles()?.filter{it.isFile&&PolishSprintRules.validReceiveStage(it.name)&&it.lastModified()<oldest}?.forEach{it.delete()}'''),
 ('Receive102(id,name,size,path,newPart())','Receive102(id,name,size,path,File.createTempFile(".connect-",".partial",FileLibrary.root(c)))'),
 ('val free=android.os.StatFs(cache.path).availableBytes\n            require(ConnectQueuePhase6.enoughSpace(size,row.part.length(),free)){"Not enough free space for receive and final file."}',
  'val free=android.os.StatFs(FileLibrary.root(c).path).availableBytes\n            require(PolishSprintRules.remainingSpace(size,row.part.length(),free)){"Not enough free space to finish receive."}'),
 ('val saved=withContext(Dispatchers.IO){FileLibrary.copy(c,name){FileInputStream(row.part)}}',
  'val saved=withContext(Dispatchers.IO){FileLibrary.finalizeReceive(c,row.part,name,size)}'),
 ('        withContext(Dispatchers.IO){row.part.delete()}\n        try{acknowledgeInternal(id)}','        try{acknowledgeInternal(id)}'),
])
edit("RemoteConnect031.kt",[
 ('        val c=connection(path)\n        try{','        val c=connection(path)\n        c.setRequestProperty("Accept-Encoding","identity")\n        try{'),
 ('            val tag=c.getHeaderField("ETag").orEmpty()', '            require(FinalRulesPhase7.identityEncoding(c.getHeaderField("Content-Encoding"))){"Unexpected transfer encoding"}\n            val tag=c.getHeaderField("ETag").orEmpty()'),
 ('val buf=ByteArray(65536)','val buf=ByteArray(256*1024)'),
])
for f in ["PolishSprintRules.kt","CaptureFormatsSprint.kt"]:shutil.copyfile(Path("patches")/f,root/f)
tests=root.parents[3].parent/"test/java/com/ddownloader/app"
tests.mkdir(parents=True,exist_ok=True)
shutil.copyfile("tests/PolishSprintRulesTest.kt",tests/"PolishSprintRulesTest.kt")
print("Sprint 1 applied")
