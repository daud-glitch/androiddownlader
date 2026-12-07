from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'Transfers.kt'
s=p.read_text()
old='expectedHash:String="") {'
assert old in s
s=s.replace(old,'expectedHash:String="", customName:String="", startPaused:Boolean=false) {',1)
old='        mutable.value=mutable.value+Transfer(UUID.randomUUID().toString(),u.toString(),if(u.path.endsWith(".m3u8",true)) name.substringBeforeLast(\'.\')+".ts" else name,connections='
assert old in s
s=s.replace(old,'''        val chosen=customName.trim().ifBlank { name }
        require(chosen.length<=120 && chosen!="." && chosen!=".." && chosen.none{it=='/' || it=='\\\\' || it.isISOControl()}) { "Invalid filename" }
        val finalName=if(u.path.endsWith(".m3u8",true)) chosen.substringBeforeLast('.')+".ts" else chosen
        mutable.value=mutable.value+Transfer(UUID.randomUUID().toString(),u.toString(),finalName,state=if(startPaused)"Paused" else "Queued",connections=''',1)
p.write_text(s)
p=root/'MainActivity.kt'
s=p.read_text()
start=s.index('        addMode?.let { mode ->')
end=s.index('        notice?.let',start)
s=s[:start]+'''        addMode?.let { mode ->
            AdvancedDownloadEditor(mode, urls, settings, onDismiss={addMode=null}, onSubmit={entries, name, options, delay, charging, limit, hash, paused ->
                val errors=mutableListOf<String>()
                entries.forEach { u ->
                    runCatching { Transfers.add(u,options,System.currentTimeMillis()+delay*60000,charging,limit,hash,name,paused) }.onFailure { errors.add(it.message ?: "Invalid download") }
                }
                addMode=null; downloadTab=0; page=Page.Downloads
                if(errors.isNotEmpty()) notice=errors.joinToString("\\n")
            })
        }
'''+s[end:]
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'))
s=p.read_text().replace('versionCode = 13','versionCode = 14').replace('versionName = "0.9.2"','versionName = "0.9.3"')
p.write_text(s)
