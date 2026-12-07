from pathlib import Path
root=next(Path('source').rglob('TorrentService.kt')).parent
def edit(file, pairs):
    p=root/file
    s=p.read_text()
    for old,new in pairs:
        assert old in s, (file,old[:100])
        s=s.replace(old,new,1)
    p.write_text(s)
edit('TorrentService.kt',[
('val details:String="")','val details:String="",val downloadLimit:Int=0,val highPriority:Set<Int> = emptySet())'),
('?:emptyList())}.getOrNull()', '?:emptyList(),downloadLimit=j.optInt("downloadLimit",0).coerceIn(0,100000),highPriority=j.optJSONArray("highPriority")?.let{a->(0 until a.length()).map{a.getInt(it)}.toSet()}?:emptySet())}.getOrNull()'),
('.put("files",JSONArray(t.files))','.put("files",JSONArray(t.files)).put("downloadLimit",t.downloadLimit).put("highPriority",JSONArray(t.highPriority.toList()))'),
('sm.uploadRateLimit(t.limit*1024);','sm.uploadRateLimit(t.limit*1024);sm.downloadRateLimit(t.downloadLimit*1024);'),
('if(it in t.selected)Priority.DEFAULT else Priority.IGNORE','if(it !in t.selected)Priority.IGNORE else if(it in t.highPriority)Priority.TOP_PRIORITY else Priority.DEFAULT'),
])
edit('TorrentPanel.kt',[
('mutableStateOf("0")','mutableStateOf(ExtraPrefs.int(c,"torrent_ratio",0,0,10).toString())'),
('mutableStateOf("128")','mutableStateOf(ExtraPrefs.int(c,"torrent_up",128,1,100000).toString())'),
('    fun task(source:String)', '''    var downloadLimit by remember{mutableStateOf(ExtraPrefs.int(c,"torrent_down",0,0,100000).toString())}
    var filter by remember{mutableStateOf("All")}
    var sort by remember{mutableStateOf("Name")}
    var search by remember{mutableStateOf("")}
    fun task(source:String)'''),
('?:0.0)\n    val pick','?:0.0,downloadLimit=downloadLimit.toIntOrNull()?.coerceIn(0,100000)?:0)\n    val pick'),
('        Row{Button(enabled=!busy&&magnet.startsWith','        OutlinedTextField(downloadLimit,{downloadLimit=it},label={Text("Download limit per task (KiB/s; 0 unlimited)")})\n        Row{Button(enabled=!busy&&magnet.startsWith'),
('        tasks.sortedBy{it.id}.forEach','''        OutlinedTextField(search,{search=it},label={Text("Search torrents")},singleLine=true,modifier=Modifier.fillMaxWidth())
        Row{listOf("All","Active","Paused","Completed","Failed").forEach{v->TextButton(onClick={filter=v}){Text(if(filter==v)"• "+v else v)}}}
        Row{listOf("Name","Progress","State").forEach{v->FilterChip(selected=sort==v,onClick={sort=v},label={Text(v)})}}
        val matches=tasks.filter{(filter=="All"||it.state==filter)&&(it.files.any{f->f.contains(search,true)}||it.id.contains(search,true)||search.isBlank())}
        val ordered=when(sort){"Progress"->matches.sortedByDescending{it.progress};"State"->matches.sortedBy{it.state};else->matches.sortedBy{it.files.firstOrNull()?.lowercase()?:it.id}}
        ordered.forEach'''),
('Text(t.details);LinearProgressIndicator','Text(t.details);Text("Limits: down "+(if(t.downloadLimit==0)"unlimited" else t.downloadLimit.toString()+" KiB/s")+" / up "+t.limit+" KiB/s · ratio "+t.ratio);LinearProgressIndicator'),
('Text(name,modifier=Modifier.weight(1f))}};Button','Text(name,modifier=Modifier.weight(1f));FilterChip(selected=index in t.highPriority,enabled=t.selected?.contains(index)==true,onClick={TorrentStore.update(t.id){it.copy(highPriority=if(index in it.highPriority)it.highPriority-index else it.highPriority+index)}},label={Text("High")})}};Button'),
])
edit('FileLibrary.kt',[
('    val visible=files.filter','''    var grid by remember{mutableStateOf(ExtraPrefs.bool(c,"file_grid",false))}
    var descending by remember{mutableStateOf(ExtraPrefs.bool(c,"file_descending",false))}
    val visible=files.filter'''),
('else->list.sortedByDescending{it.lastModified()}}}','else->list.sortedByDescending{it.lastModified()}}.let{if(descending)it.reversed() else it}}'),
('        if(busy)LinearProgressIndicator','''        Row{FilterChip(selected=!grid,onClick={grid=false;ExtraPrefs.put(c,"file_grid",false)},label={Text("List")});FilterChip(selected=grid,onClick={grid=true;ExtraPrefs.put(c,"file_grid",true)},label={Text("Grid")});TextButton(onClick={descending=!descending;ExtraPrefs.put(c,"file_descending",descending)}){Text(if(descending)"Reverse order ✓" else "Reverse order")}}
        Text("Visible: "+visible.size+" files · "+(visible.sumOf{it.length()}/1024)+" KiB",style=MaterialTheme.typography.bodySmall)
        TextButton(onClick={bulk=visible.map{it.name}.toSet()-bulk},enabled=!busy){Text("Invert visible selection")}
        if(busy)LinearProgressIndicator'''),
('        visible.forEach{f->key(f.path)', '''        if(grid) visible.chunked(2).forEach{pair->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            pair.forEach{f->OutlinedCard(Modifier.weight(1f)){Column(Modifier.padding(8.dp)){
                Checkbox(checked=f.name in bulk,onCheckedChange={on->bulk=if(on)bulk+f.name else bulk-f.name},enabled=!busy)
                FileTypeIcon(f.name);Text(f.name,maxLines=2);Text((f.length()/1024).toString()+" KiB")
                TextButton(enabled=!busy,onClick={if(LibraryRules.category(f.name) in listOf("Audio","Video"))play(f) else external(f,false)}){Text("Open")}
                TextButton(enabled=!busy,onClick={rename=f;newName=f.name}){Text("Rename")}
            }}}
            if(pair.size==1)Spacer(Modifier.weight(1f))
        }}
        else visible.forEach{f->key(f.path)'''),
])
edit('MainActivity.kt',[
('"Browser" to "text zoom image loading homepage search engine",','"Browser" to "text zoom image loading homepage search engine",\n        "Torrents" to "torrent upload download bandwidth seeding ratio",\n        "Storage" to "file grid list sorting library",'),
('            "Privacy and backup" -> ReleaseSettingsPanel','''            "Torrents" -> {
                ExtraNumber("Default torrent download limit (KiB/s; 0 unlimited)","torrent_down",0,0,100000)
                ExtraNumber("Default torrent upload limit (KiB/s)","torrent_up",128,1,100000)
                ExtraNumber("Default seeding ratio (0 stops at completion)","torrent_ratio",0,0,10)
                Text("Defaults apply to newly added torrents. Upload may occur during download.",style=MaterialTheme.typography.bodySmall)
            }
            "Storage" -> {
                ExtraToggle("Default file grid view","file_grid",false)
                ExtraToggle("Reverse file sorting","file_descending",false)
                Text("Files remain in the managed library; use the Android folder picker to export.",style=MaterialTheme.typography.bodySmall)
            }
            "Privacy and backup" -> ReleaseSettingsPanel'''),
('DDownloader 0.9.4','DDownloader 0.9.5'),
])
p=next(Path('source').rglob('app/build.gradle.kts'))
s=p.read_text().replace('versionCode = 15','versionCode = 16').replace('versionName = "0.9.4"','versionName = "0.9.5"')
p.write_text(s)
