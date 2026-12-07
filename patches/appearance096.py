from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt'
s=p.read_text()
def change(a,b):
    global s
    assert a in s, a[:100]
    s=s.replace(a,b,1)
change('    val awake by ExtraPrefs.awake.collectAsState()', '''    val appearance by AppearancePrefs.state.collectAsState()
    LaunchedEffect(Unit){AppearancePrefs.load(context)}
    val awake by ExtraPrefs.awake.collectAsState()''')
change('        ModalNavigationDrawer(drawerState = drawer', '        CustomizedAppearance(appearance) {\n        ModalNavigationDrawer(drawerState = drawer')
change('        addMode?.let { mode ->','        }\n        addMode?.let { mode ->')
change('"Appearance" to "theme light dark AMOLED system"','"Appearance" to "theme light dark AMOLED system accent color text size compact layout"')
change('            "Appearance" -> Card { Column(Modifier.fillMaxWidth().padding(12.dp)){ listOf("System","Light","Dark","AMOLED").forEach{theme->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(settings.theme==theme,{onTheme(theme)});Text(theme)}} } }', '''            "Appearance" -> {
                Card { Column(Modifier.fillMaxWidth().padding(12.dp)){ listOf("System","Light","Dark","AMOLED").forEach{theme->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(settings.theme==theme,{onTheme(theme)});Text(theme)}} } }
                AppearanceOptionsPanel()
            }''')
change('val matches = tasks.filter { (selected == 0 || it.state == tabs[selected]) && it.name.contains(query,true) }\n    val filtered = when(order) { "Name" -> matches.sortedBy{it.name.lowercase()}; "Size" -> matches.sortedByDescending{it.total}; "Progress" -> matches.sortedByDescending{VisualRules.fraction(it.bytes,it.total)}; else -> matches }','''val filtered = remember(tasks,selected,query,order) {
        val matches = tasks.filter { (selected == 0 || it.state == tabs[selected]) && it.name.contains(query,true) }
        when(order) { "Name" -> matches.sortedBy{it.name.lowercase()}; "Size" -> matches.sortedByDescending{it.total}; "Progress" -> matches.sortedByDescending{VisualRules.fraction(it.bytes,it.total)}; else -> matches }
    }''')
change('Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {\n        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){FileTypeIcon(t.name)', '''Column(Modifier.padding(if(AppearancePrefs.state.collectAsState().value.compact)8.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(if(AppearancePrefs.state.collectAsState().value.compact)4.dp else 8.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){FileTypeIcon(t.name)''')
s=s.replace('DDownloader 0.9.5','DDownloader 0.9.6').replace('DDownloader 0.9.1 — Download manager','DDownloader 0.9.6 — Download manager')
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'))
s=p.read_text().replace('versionCode = 16','versionCode = 17').replace('versionName = "0.9.5"','versionName = "0.9.6"')
p.write_text(s)
