from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt'
s=p.read_text()
start=s.index('@Composable private fun SettingsScreen(')
end=s.index('@Composable private fun TransferCard',start)
s=s[:start]+'''@Composable private fun SettingsScreen(settings: Settings, onTheme: (String) -> Unit, onWifi: (Boolean) -> Unit, onConnections: (Int) -> Unit, restore: suspend (BackupSettings)->Unit) {
    val c=LocalContext.current
    var search by rememberSaveable { mutableStateOf("") }
    var section by rememberSaveable { mutableStateOf("") }
    val categories=listOf(
        "Appearance" to "theme light dark AMOLED system",
        "Downloads" to "connections concurrent queue retry timeout",
        "Network" to "wifi bandwidth mobile data",
        "Browser" to "text zoom image loading",
        "Privacy and backup" to "tracker blocking export restore settings",
        "General" to "keep screen awake version diagnostics"
    )
    OutlinedTextField(search,{search=it},label={Text("Search settings")},leadingIcon={Icon(Icons.Default.Search,null)},singleLine=true,modifier=Modifier.fillMaxWidth())
    if(section.isNotEmpty() && search.isBlank()) TextButton(onClick={section=""}){Text("Back to settings")}
    categories.filter{(section.isEmpty() || search.isNotBlank() || it.first==section) && (search.isBlank() || (it.first+" "+it.second).contains(search,true))}.forEach{(name,description)->
        OutlinedCard(onClick={section=name;search=""},modifier=Modifier.fillMaxWidth()){
            Column(Modifier.padding(14.dp)){Text(name,style=MaterialTheme.typography.titleMedium);Text(description,style=MaterialTheme.typography.bodySmall)}
        }
        if(section==name || search.isNotBlank()) when(name){
            "Appearance" -> Card { Column(Modifier.fillMaxWidth().padding(12.dp)){ listOf("System","Light","Dark","AMOLED").forEach{theme->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(settings.theme==theme,{onTheme(theme)});Text(theme)}} } }
            "Downloads" -> {
                Text("Connections per download: "+settings.connections)
                Slider(settings.connections.toFloat(),{onConnections(it.toInt())},valueRange=1f..32f,steps=30)
                AdvancedSettingsPanel()
                ExtraNumber("Retry attempts per segment","retries",3,1,10)
                ExtraNumber("Connection timeout (seconds)","connect",15,5,120)
                ExtraNumber("Read timeout (seconds)","read",15,5,120)
                Text("HTTP controls apply to new connections; queue limits apply to newly started tasks.",style=MaterialTheme.typography.bodySmall)
            }
            "Network" -> {
                Row(verticalAlignment=Alignment.CenterVertically){Text("Wi-Fi only for new downloads",Modifier.weight(1f));Switch(settings.wifi,onWifi)}
                Text("Mobile data may incur charges when Wi-Fi only is off.")
                Text("Bandwidth and concurrency controls are under Downloads.")
            }
            "Browser" -> {
                ExtraNumber("Page text zoom (%)","zoom",100,75,200)
                ExtraToggle("Load website images","images",true)
                Text("Browser preferences apply to newly created tabs. Secure connection checks remain enabled.",style=MaterialTheme.typography.bodySmall)
            }
            "Privacy and backup" -> ReleaseSettingsPanel(settings,restore)
            "General" -> {
                ExtraToggle("Keep screen awake while app is open","awake",false)
                Text("DDownloader 0.9.2")
                Text("Additional browser and general preferences are stored locally; the current backup format covers original settings only.",style=MaterialTheme.typography.bodySmall)
            }
        }
    }
    if(categories.none{(it.first+" "+it.second).contains(search,true)}) Text("No matching settings")
}
'''+s[end:]
old='}); AdvancedSettingsPanel(); ReleaseSettingsPanel(settings) { b ->'
assert old in s
s=s.replace(old,'}, restore = { b ->',1)
old='PrivacyPrefs.set(context,b.tracker) } }'
assert old in s
s=s.replace(old,'PrivacyPrefs.set(context,b.tracker) }) }',1)
old='    val haptic = LocalHapticFeedback.current'
assert old in s
s=s.replace(old,old+'''
    val awake by ExtraPrefs.awake.collectAsState()
    DisposableEffect(awake) {
        val w=(context as? android.app.Activity)?.window
        if(awake) w?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else w?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { w?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    LaunchedEffect(Unit){ExtraPrefs.awake.value=ExtraPrefs.bool(context,"awake",false)}
''',1)
p.write_text(s)
p=root/'HttpEngine.kt'
s=p.read_text()
assert 'connectTimeout=15000;readTimeout=15000' in s
s=s.replace('connectTimeout=15000;readTimeout=15000','connectTimeout=ExtraPrefs.int(context,"connect",15,5,120)*1000;readTimeout=ExtraPrefs.int(context,"read",15,5,120)*1000')
assert '++attempts>=3' in s
s=s.replace('++attempts>=3','++attempts>=ExtraPrefs.int(context,"retries",3,1,10)')
p.write_text(s)
p=root/'Browser.kt'
s=p.read_text()
assert 'settings.domStorageEnabled = true' in s
s=s.replace('settings.domStorageEnabled = true','settings.domStorageEnabled = true\n    settings.textZoom = ExtraPrefs.int(context,"zoom",100,75,200)\n    settings.loadsImagesAutomatically = ExtraPrefs.bool(context,"images",true)',1)
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'))
s=p.read_text().replace('versionCode = 12','versionCode = 13').replace('versionName = "0.9.1"','versionName = "0.9.2"')
p.write_text(s)
