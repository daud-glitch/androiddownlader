from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
def edit(file,a,b):
 p=root/file;s=p.read_text();assert a in s,(file,a[:100]);p.write_text(s.replace(a,b,1))
p=root/'MainActivity.kt';s=p.read_text()
a='    val visibleCategories=categories.withIndex().filter{(_,category)->settingsMatch(search,category.first,category.second,category.third)}'
assert a in s
s=s.replace(a,'''    val uxRevision by SettingsUX027.revision.collectAsState()
    val advancedMode=remember(uxRevision){SettingsUX027.advanced(c)}
    val visibleCategories=categories.withIndex().filter{(_,category)->ProfileRules027.visible(category.first,advancedMode,search)&&settingsMatch(search,category.first,category.second,category.third,ProfileRules027.synonyms(category.first))}''')
s=s.replace('    SettingsIntro026()','    SettingsIntro026()\n    SettingsMode027(advancedMode){SettingsUX027.setAdvanced(c,it);section=""}',1)
a='SettingsSlider("Connections per download","Parallel connections for each new HTTP transfer.",settings.connections,1,32,onConnections)'
assert a in s
s=s.replace(a,'''DownloadProfiles027(settings,onConnections)
                PresetNumber026("Connections per download","connections",settings.connections,8,1,32){onConnections(it);SettingsUX027.changed(c,"Connections per download")}''',1)
# Refresh the legacy advanced queue panel when a profile changes.
s=s.replace('                AdvancedSettingsPanel()','                key(uxRevision){AdvancedSettingsPanel()}',1)
p.write_text(s)
p=root/'ExtraPrefs.kt';s=p.read_text()
a='var value by remember(k){mutableIntStateOf(ExtraPrefs.int(c,k,d,min,max))}'
assert a in s
s=s.replace(a,'''val revision by SettingsUX027.revision.collectAsState()
    val value=remember(k,revision){ExtraPrefs.int(c,k,d,min,max)}''',1)
s=s.replace('PresetNumber026(label,k,value,d,min,max){value=it;ExtraPrefs.put(c,k,it)}','PresetNumber026(label,k,value,d,min,max){ExtraPrefs.put(c,k,it);SettingsUX027.changed(c,label)}',1)
s=s.replace('Switch(value,{value=it;ExtraPrefs.put(c,k,it)},modifier=Modifier.semantics{contentDescription=label})','Switch(value,{value=it;ExtraPrefs.put(c,k,it);SettingsUX027.changed(c,label)},modifier=Modifier.semantics{contentDescription=label})',1)
p.write_text(s)
p=root/'SettingsUX026.kt';s=p.read_text()
s=s.replace('TextButton(onClick={draft=value.toString();custom=true}){Text("Custom value")}','TextButton(onClick={draft=value.toString();custom=true}){Text("Custom value")}\n                if(value!=default)TextButton(onClick={onChange(default);open=false}){Text("Restore default")}',1)
p.write_text(s)
p=root/'SettingsArchive.kt';s=p.read_text().replace('private val boolKeys=("','private val boolKeys=("settings_advanced ',1)
s=s.replace('"General" to "awake performance_mode",','"General" to "awake performance_mode settings_advanced",',1)
s=s.replace('check(editor.commit()){"Cannot save preferences"}','check(editor.commit()){"Cannot save preferences"}\n        SettingsUX027.revision.value++',1)
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 50' in s;p.write_text(s.replace('versionCode = 50','versionCode = 51').replace('versionName = "0.9.26"','versionName = "0.9.27"'))
test=p.parent/'src/test/java/com/ddownloader/app/Profile027Test.kt'
test.write_text('''package com.ddownloader.app
import org.junit.Test
import org.junit.Assert.*
class Profile027Test{
 @Test fun matching(){
  assertEquals("Standard",ProfileRules027.match(8,3,3,5))
  assertEquals("Custom",ProfileRules027.match(8,3,3,1))
  assertEquals("Battery Saver",ProfileRules027.match(2,1,2,10))
 }
 @Test fun visibility(){
  assertFalse(ProfileRules027.visible("Torrents",false,""))
  assertTrue(ProfileRules027.visible("Torrents",false,"torrent"))
  assertTrue(ProfileRules027.visible("Torrents",true,""))
  assertTrue(ProfileRules027.visible("Downloads",false,""))
 }
}
''')
