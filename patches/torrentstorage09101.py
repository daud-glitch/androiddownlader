from pathlib import Path
root=next(Path('source').rglob('TorrentService.kt')).parent
def edit(file,pairs):
 p=root/file;s=p.read_text()
 for old,new in pairs:
  assert old in s,(file,old[:120])
  s=s.replace(old,new,1)
 p.write_text(s)
edit('TorrentService.kt',[
 ('val highPriority:Set<Int> = emptySet())','val highPriority:Set<Int> = emptySet(),val extraTrackers:List<String> = emptyList(),val peerRows:List<String> = emptyList(),val trackerRows:List<String> = emptyList())'),
 ('highPriority=j.optJSONArray("highPriority")?.let{a->(0 until a.length()).map{a.getInt(it)}.toSet()}?:emptySet())','highPriority=j.optJSONArray("highPriority")?.let{a->(0 until a.length()).map{a.getInt(it)}.toSet()}?:emptySet(),extraTrackers=j.optJSONArray("extraTrackers")?.let{a->(0 until a.length()).map{a.getString(it)}}?:emptyList())'),
 ('.put("highPriority",JSONArray(t.highPriority.toList()))','.put("highPriority",JSONArray(t.highPriority.toList())).put("extraTrackers",JSONArray(t.extraTrackers))'),
 ('try{sm.start();','''try{sm.start();val pack=sm.settings();pack.setEnableLsd(ExtraPrefs.bool(this,"torrent_lsd",false));pack.setEnableDht(ExtraPrefs.bool(this,"torrent_dht",true));sm.applySettings(pack);'''),
 ('sm.maxConnections(ExtraPrefs.int(this,"torrent_peers",50,5,200));handle.resume()','''sm.maxConnections(ExtraPrefs.int(this,"torrent_peers",50,5,200))
            if(ExtraPrefs.bool(this,"torrent_sequential",false))handle.setFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD)
            else handle.unsetFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD)
            t.extraTrackers.forEach{url->if(handle.trackers().none{it.url()==url})handle.addTracker(AnnounceEntry(url))}
            handle.resume()'''),
 ('var ticks=0;var seededSince','var trackerSnapshot=emptyList<String>();var peerSnapshot=emptyList<String>();var ticks=0;var seededSince'),
 ('val s=handle.status();','''if(ticks%5==0){
                    peerSnapshot=runCatching{handle.peerInfo().take(100).mapIndexed{i,p->"Peer "+(i+1)+" · "+p.client().take(80)+" · "+(p.progress()*100).toInt()+"% · down "+p.downSpeed()/1024+" KiB/s · up "+p.upSpeed()/1024+" KiB/s"}}.getOrDefault(emptyList())
                    trackerSnapshot=runCatching{handle.trackers().take(100).map{it.url().substringBefore('?')+" · tier "+it.tier()}}.getOrDefault(emptyList())
                }
                val s=handle.status();'''),
 ('it.copy(progress=s.progress(),details=','it.copy(progress=s.progress(),peerRows=peerSnapshot,trackerRows=trackerSnapshot,details='),
])
edit('TorrentPanel.kt',[
 ('Text(t.details);Text("Metadata:', 'Text(t.details);TorrentDetailsPanel(t);Text("Metadata:'),
])
edit('MainActivity.kt',[
 ('ExtraToggle("Enable DHT metadata discovery","torrent_dht",true)','''ExtraToggle("Enable DHT metadata discovery","torrent_dht",true)
                ExtraToggle("Enable local peer discovery","torrent_lsd",false)
                ExtraToggle("Prefer sequential piece downloading","torrent_sequential",false)
                Text("Discovery and sequential preferences apply when a torrent session starts. Only use torrents you have permission to share.")'''),
])
edit('StorageTools.kt',[
 ('        Text("Displays up to 200 matching entries.','        FolderOperationsPanel(f,loading){folder=null;folder=f}\n        Text("Displays up to 200 matching entries.'),
])
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text().replace('versionCode = 25','versionCode = 26').replace('versionName = "0.9.10"','versionName = "0.9.10.1"');p.write_text(s)
