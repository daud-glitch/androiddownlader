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
p.write_text(s.replace('versionCode = 60','versionCode = 63').replace('versionName = "0.9.30.4"','versionName = "0.9.33"'))

p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text()
a='dependencies {'
assert a in s
p.write_text(s.replace(a,a+'\n    implementation("com.journeyapps:zxing-android-embedded:4.3.0")',1))


# Branded updater: preserve the rest of the About panel and startup flow.
import shutil
shutil.copyfile(Path('patches/OfficialUpdates.kt'),root/'OfficialUpdates.kt')
p=root/'SettingsArchive.kt';s=p.read_text()
old='''    TextButton(onClick={open("https://github.com/daud-glitch/androiddownlader/releases")}){Text("Check published updates")}
    Text("Opens the official project releases page. Updates are not downloaded or installed automatically.",style=MaterialTheme.typography.bodySmall)'''
assert s.count(old)==1
p.write_text(s.replace(old,'    OfficialUpdatePanel()',1))
p=root/'MainActivity.kt';s=p.read_text()
old='            var showStartup by remember'
assert s.count(old)==1
p.write_text(s.replace(old,'            LaunchedEffect(Unit){ OfficialUpdates.schedule(this@MainActivity) }\n'+old,1))
app=next(Path('source').rglob('app/build.gradle.kts')).parent
p=app/'build.gradle.kts';s=p.read_text()
if 'androidx.work:work-runtime-ktx' not in s:
    s=s.replace('dependencies {','dependencies {\n    implementation("androidx.work:work-runtime-ktx:2.9.1")',1)
p.write_text(s)
p=app/'src/main/AndroidManifest.xml';s=p.read_text()
for permission in ['REQUEST_INSTALL_PACKAGES','POST_NOTIFICATIONS']:
    if 'android.permission.'+permission not in s:
        s=s.replace('<application','<uses-permission android:name="android.permission.'+permission+'" />\n    <application',1)
assert s.count('</application>')==1
provider='''        <provider android:name="com.ddownloader.app.OfficialUpdateFileProvider" android:authorities="APP_ID_PLACEHOLDER.officialupdates" android:exported="false" android:grantUriPermissions="true">
            <meta-data android:name="android.support.FILE_PROVIDER_PATHS" android:resource="@xml/official_update_paths" />
        </provider>
    '''
provider=provider.replace('APP_ID_PLACEHOLDER', '$'+'{applicationId}')
p.write_text(s.replace('</application>',provider+'</application>',1))
xml=app/'src/main/res/xml'
xml.mkdir(exist_ok=True)
(xml/'official_update_paths.xml').write_text('''<?xml version="1.0" encoding="utf-8"?>
<paths xmlns:android="http://schemas.android.com/apk/res/android">
    <cache-path name="verified_update" path="official-updates/" />
</paths>
''')
