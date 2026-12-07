from pathlib import Path
root=next(Path('source').rglob('TorrentService.kt')).parent
def edit(file,pairs):
 p=root/file;s=p.read_text()
 for old,new in pairs:
  assert old in s,(file,old[:120])
  s=s.replace(old,new,1)
 p.write_text(s)
edit('TorrentService.kt',[
 ('jobs.size<3','jobs.size<ExtraPrefs.int(this,"torrent_jobs",3,1,3)'),
 ('Three concurrent jobs maximum','Configured concurrent job limit reached'),
 ('sm.startDht();','if(ExtraPrefs.bool(this,"torrent_dht",true))sm.startDht();'),
 ('var ticks=0','var ticks=0;var seededSince=0L;var applied=t.highPriority;val seedMinutes=ExtraPrefs.int(this,"torrent_seed_minutes",0,0,10080)'),
 ('val s=handle.status();','''val latest=TorrentStore.tasks.value.find{it.id==t.id}?:t
                if(latest.highPriority!=applied){
                    handle.prioritizeFiles(Array(files.size){i->if(i !in t.selected)Priority.IGNORE else if(i in latest.highPriority)Priority.TOP_PRIORITY else Priority.DEFAULT})
                    applied=latest.highPriority
                }
                val s=handle.status();
                if(s.isFinished()&&seededSince==0L)seededSince=android.os.SystemClock.elapsedRealtime()
                if(!s.isFinished())seededSince=0L
                '''),
 ('t.ratio<=0||ratio>=t.ratio','t.ratio<=0||ratio>=t.ratio||(seedMinutes>0&&seededSince>0&&android.os.SystemClock.elapsedRealtime()-seededSince>=seedMinutes*60000L)'),
 ('val handle=h?:error("Torrent not added");handle.resume()','val handle=h?:error("Torrent not added");handle.setMaxConnections(ExtraPrefs.int(this,"torrent_peers",50,5,200));handle.resume()'),
])
edit('TorrentPanel.kt',[
 ('if(t.state in listOf("Active","Preparing"))TextButton','''if(t.state=="Active"){
                Text("Live priority for selected files")
                t.selected.orEmpty().sorted().take(200).forEach{index->Row{
                    Text(t.files.getOrNull(index).orEmpty(),Modifier.weight(1f))
                    FilterChip(selected=index in t.highPriority,onClick={TorrentStore.update(t.id){it.copy(highPriority=if(index in it.highPriority)it.highPriority-index else it.highPriority+index)}},label={Text("High")})
                }}
            }
            if(t.state in listOf("Active","Preparing"))TextButton'''),
 ('Text(t.details);Text("Limits:','Text(t.details);Text("Metadata: "+t.files.size+" files · job "+t.id.take(8));Text("Limits:'),
])
edit('MainActivity.kt',[
 ('ExtraNumber("Default seeding ratio (0 stops at completion)","torrent_ratio",0,0,10)','''ExtraNumber("Default seeding ratio (0 stops at completion)","torrent_ratio",0,0,10)
                ExtraNumber("Concurrent torrent jobs","torrent_jobs",3,1,3)
                ExtraNumber("Peer connection limit per torrent","torrent_peers",50,5,200)
                ExtraNumber("Seeding time limit in minutes (0 unlimited)","torrent_seed_minutes",0,0,10080)
                ExtraToggle("Enable DHT metadata discovery","torrent_dht",true)'''),
 ('ExtraToggle("Reverse file sorting","file_descending",false)','''ExtraToggle("Reverse file sorting","file_descending",false)
                ExtraToggle("Automatically organize exported files into category folders","category_folders",false)
                ExtraNumber("Minimum free storage reserve (MiB)","storage_reserve",128,0,32768)
                StorageToolsPanel()'''),
])
edit('HttpEngine.kt',[
 ('require(total<0 || android.os.StatFs(dir.path).availableBytes >= total.coerceAtMost(Long.MAX_VALUE/2)*2)','require(android.os.StatFs(dir.path).availableBytes >= ExtraPrefs.int(context,"storage_reserve",128,0,32768).toLong()*1048576 && (total<0 || android.os.StatFs(dir.path).availableBytes-ExtraPrefs.int(context,"storage_reserve",128,0,32768).toLong()*1048576 >= total.coerceAtMost(Long.MAX_VALUE/2)*2))'),
])
edit('DestinationPrefs.kt',[
 ('val parent=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree))','''var parent=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree))
        if(ExtraPrefs.bool(c,"category_folders",false)){
            val folder=androidx.documentfile.provider.DocumentFile.fromTreeUri(c,tree)?:error("Cannot access selected folder")
            val name=LibraryRules.category(t.name)
            val child=folder.findFile(name)?:folder.createDirectory(name)?:error("Cannot create category folder")
            require(child.isDirectory){"Category folder conflict"}
            parent=child.uri
        }'''),
])
edit('FileLibrary.kt',[
 ('        Text("File library",style=MaterialTheme.typography.headlineSmall);','        Text("File library",style=MaterialTheme.typography.headlineSmall);AuthorizedFolderPanel();'),
])
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text().replace('versionCode = 24','versionCode = 25').replace('versionName = "0.9.9.1"','versionName = "0.9.10"');p.write_text(s)
