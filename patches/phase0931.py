from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt';s=p.read_text()
a='    var fileType by rememberSaveable{mutableStateOf("Everything")}'
assert a in s
s=s.replace(a,a+'\n    var remoteOpen by rememberSaveable{mutableStateOf(false)}',1)
a='                    PremiumDrawerRow("Settings"'
i=s.index(a)
s=s[:i]+'''                    PremiumDrawerRow("Remote Connect",Icons.Default.Language,Color.Gray,false){remoteOpen=true;scope.launch{drawer.close()}}
'''+s[i:]
a='        ModalNavigationDrawer(drawerState = drawer,'
assert a in s
s=s.replace(a,'''        if(remoteOpen){RemoteConnect031{remoteOpen=false}}else '''+a.lstrip(),1)
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text()
assert 'versionCode = 60' in s
p.write_text(s.replace('versionCode = 60','versionCode = 62').replace('versionName = "0.9.30.4"','versionName = "0.9.32"'))

p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text()
a='dependencies {'
assert a in s
p.write_text(s.replace(a,a+'\n    implementation("com.journeyapps:zxing-android-embedded:4.3.0")',1))
