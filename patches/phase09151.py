from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'HttpEngine.kt';s=p.read_text()
a=s.index('    private fun validateDownloadResponse')
b=s.index('    private fun connection',a)
s=s[:a]+'''    private fun validateDownloadResponse(c:HttpURLConnection,name:String){
        ResponseIdentity.validate(c.contentType,name,c.getHeaderField("Content-Disposition"))
    }
'''+s[b:]
anchor='            validateDownloadResponse(probe,t.name)'
assert anchor in s
s=s.replace(anchor,'''            validateDownloadResponse(probe,t.name)
            val original=runCatching{URL(t.url).path.substringAfterLast('/')}.getOrDefault("")
            if(t.name=="download" || t.name==original || !t.name.contains('.')){
                val suggested=ResponseIdentity.suggestedName(probe.getHeaderField("Content-Disposition"),probe.url,probe.contentType)
                Transfers.update(t.id){current->current.copy(name=LibraryRules.uniqueName(suggested){candidate->Transfers.tasks.value.any{it.id!=t.id&&it.name.equals(candidate,true)&&it.state!="Cancelled"}})}
            }''',1)
# Ensure actual transfer uses the updated name when validating responses.
s=s.replace('validateDownloadResponse(c,t.name)','validateDownloadResponse(c,Transfers.tasks.value.firstOrNull{it.id==t.id}?.name?:t.name)')
p.write_text(s)
p=root/'DownloadInspection.kt';s=p.read_text()
a='val type=c.contentType ?: "Unknown type"'
assert a in s
s=s.replace(a,a+'\n                    val suggested=ResponseIdentity.suggestedName(c.getHeaderField("Content-Disposition"),c.url,type)',1)
s=s.replace('(if(size>=0) "%.2f MiB".format(size/1048576.0) else "Unknown size")+" · "+type+','suggested+" · "+(if(size>=0) "%.2f MiB".format(size/1048576.0) else "Unknown size")+" · "+type+',1)
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 33' in s;p.write_text(s.replace('versionCode = 33','versionCode = 34').replace('versionName = "0.9.15"','versionName = "0.9.15.1"'))
