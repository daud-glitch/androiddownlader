from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt'
s=p.read_text()
start=s.index('    val categories=listOf(',s.index('@Composable private fun SettingsScreen'))
end=s.index('        if(section==name || search.isNotBlank()) when(name){',start)
s=s[:start]+'''    val categories=listOf(
        Triple("General","Startup and application behavior","keep screen awake version"),
        Triple("Downloads","Connections, queue and recovery","connections concurrent queue retry timeout bandwidth"),
        Triple("Network","Network restrictions and data usage","wifi mobile data"),
        Triple("Browser","Navigation and website display","text zoom image loading homepage search engine"),
        Triple("Media & Conversion","Media detection and output formats","video audio hls dash mp4 mp3"),
        Triple("Torrents","Bandwidth and seeding defaults","torrent upload download bandwidth seeding ratio"),
        Triple("Storage","File library and layout","file grid list sorting library"),
        Triple("Notifications","Android notification preferences","notification alerts sound vibration"),
        Triple("Scheduler","Scheduled transfer conditions","schedule charging wifi delay"),
        Triple("Appearance","Themes, colors and layout","theme light dark AMOLED system accent color text size compact layout"),
        Triple("Media Player","Playback preferences","playback subtitles speed"),
        Triple("Privacy and backup","Protection and original settings backup","tracker blocking export restore settings"),
        Triple("Backup & Restore","Backup scope and limitations","backup restore export import"),
        Triple("Advanced","Device and application diagnostics","diagnostics memory battery"),
        Triple("About","Application information","developer version package")
    )
    val icons=listOf("⚙","↓","↔","◎","▶","⇄","▣","!","◷","◐","▷","◇","↺","≡","ⓘ")
    androidx.activity.compose.BackHandler(enabled=section.isNotEmpty()||search.isNotBlank()){
        if(search.isNotBlank())search="" else section=""
    }
    if(section.isEmpty()) {
        Text("Settings",style=MaterialTheme.typography.headlineSmall)
        Text("DDownloader · by Muhammad Daud",style=MaterialTheme.typography.bodySmall)
    } else TextButton(onClick={section="";search=""}){Text("‹ All settings")}
    OutlinedTextField(search,{search=it},label={Text("Search settings")},leadingIcon={Icon(Icons.Default.Search,null)},trailingIcon={if(search.isNotBlank())IconButton(onClick={search=""}){Icon(Icons.Default.Close,"Clear search")}},singleLine=true,modifier=Modifier.fillMaxWidth())
    categories.forEachIndexed{index,(name,description,keywords)->
        if((section.isEmpty() || search.isNotBlank() || name==section) && (search.isBlank() || (name+" "+description+" "+keywords).contains(search,true))){
        if(section!=name || search.isNotBlank()) OutlinedCard(onClick={section=name;search=""},modifier=Modifier.fillMaxWidth()){
            Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Text(icons[index],color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.headlineSmall)
                Column(Modifier.weight(1f)){Text(name,style=MaterialTheme.typography.titleMedium);Text(description,style=MaterialTheme.typography.bodySmall)}
                Text("›",color=MaterialTheme.colorScheme.primary)
            }
        } else Text(name,style=MaterialTheme.typography.headlineSmall)
'''+s[end:]
old='''    if(categories.none{(it.first+" "+it.second).contains(search,true)}) Text("No matching settings")'''
assert old in s
s=s.replace(old,'''    }
    if(categories.none{(it.first+" "+it.second+" "+it.third).contains(search,true)}) Text("No matching settings")''',1)
anchor='            "Privacy and backup" -> ReleaseSettingsPanel(settings,restore)'
assert anchor in s
s=s.replace(anchor,'''            "Media & Conversion" -> {
                Text("Use the browser media selector for supported authorized resources. Global quality and conversion defaults are not yet available.")
            }
            "Notifications" -> {
                Text("Manage notification channels, sound and vibration in Android settings.")
                TextButton(onClick={
                    runCatching { c.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,c.packageName).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }){Text("Open Android notification settings")}
            }
            "Scheduler" -> {
                Text("Set start delay, Wi-Fi and charging conditions in the download editor. Recurring schedules are not yet available.")
            }
            "Media Player" -> Text("Playback controls are available in the player. Global playback defaults are not yet available.")
            "Backup & Restore" -> {
                Text("The existing export and restore tools cover original settings only. New preferences and task history are not included.")
                ReleaseSettingsPanel(settings,restore)
            }
            "Advanced" -> {
                Text("Android API: "+android.os.Build.VERSION.SDK_INT)
                val am=c.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
                val info=android.app.ActivityManager.MemoryInfo()
                var memory by remember { mutableStateOf("") }
                TextButton(onClick={am.getMemoryInfo(info);memory="Available device memory: "+(info.availMem/1048576)+" MiB / "+(info.totalMem/1048576)+" MiB"}){Text("Read device memory snapshot")}
                if(memory.isNotBlank())Text(memory)
                Text("This is device-wide available memory, not application PSS or a performance benchmark.",style=MaterialTheme.typography.bodySmall)
            }
            "About" -> {
                Text("DDownloader",style=MaterialTheme.typography.headlineSmall)
                Text("by Muhammad Daud")
                Text("Version "+runCatching{c.packageManager.getPackageInfo(c.packageName,0).versionName}.getOrNull())
                Text("Package: "+c.packageName)
            }
'''+anchor,1)
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'))
s=p.read_text().replace('versionCode = 18','versionCode = 19').replace('versionName = "1.0-rc1"','versionName = "0.9.7"')
p.write_text(s)
