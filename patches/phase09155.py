from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt';s=p.read_text()
i=s.index('@Composable private fun SettingsScreen(')
j=s.index('@Composable private fun TransferCard',i)
part=s[i:j]
a=part.index('    val icons=listOf(')
b=part.index(' when(name){',a)
part=part[:a]+'''    val visibleCategories=categories.withIndex().filter{(_,category)->settingsMatch(search,category.first,category.second,category.third)}
    androidx.activity.compose.BackHandler(enabled=section.isNotEmpty()||search.isNotBlank()){
        if(search.isNotBlank()){search="";section=""}else section=""
    }
    OutlinedTextField(search,{search=it;section=""},placeholder={Text("Search settings")},leadingIcon={Icon(Icons.Default.Search,null)},trailingIcon={if(search.isNotBlank())IconButton(onClick={search="";section=""}){Icon(Icons.Default.Close,"Clear search")}},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
    Text(if(search.isBlank())"Customize DDownloader" else visibleCategories.size.toString()+" matching categories",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    visibleCategories.forEach{(index,category)->
        val (name,description,keywords)=category
        key(name){
            SettingsCategory(index,name,description,section==name,{section=if(section==name)"" else name}){
                when(name){'''+part[b+len(' when(name){'):]
# The original two closing braces before the empty-state are for the category filter and loop.
# New structure requires closing when, SettingsCategory, key and forEach.
a=part.index('    if(categories.none')
prefix=part[:a]
prefix=prefix.rstrip()+'\n    }\n'
part=prefix+'''    if(visibleCategories.isEmpty())Text("No matching settings. Try speed, browser, storage or theme.",style=MaterialTheme.typography.bodyMedium)
}
'''
old='Text("Connections per download: "+settings.connections)\n                Slider(settings.connections.toFloat(),{onConnections(it.toInt())},valueRange=1f..32f,steps=30)'
assert old in part
part=part.replace(old,'SettingsSlider("Connections per download","Parallel connections for each new HTTP transfer.",settings.connections,1,32,onConnections)',1)
# Keep every existing section body and preference key intact.
import re
part,n=re.subn(r'Card \{ Column\(Modifier\.fillMaxWidth\(\)\.padding\(12\.dp\)\)\{ listOf\("System","Light","Dark","AMOLED"\)\.forEach\{theme->Row\(verticalAlignment=Alignment\.CenterVertically\)\{RadioButton\(settings\.theme==theme,\{onTheme\(theme\)\}\);Text\(theme\)\}\} \} \}', 'SettingChoice("Theme",settings.theme,listOf("System","Light","Dark","AMOLED"),onTheme)',part,count=1)
s=s[:i]+part+s[j:];p.write_text(s)
p=root/'AppearanceOptions.kt';s=p.read_text()
a='listOf("Default","Blue","Teal","Purple","Orange").forEach{a->Row{RadioButton(v.accent==a,{AppearancePrefs.save(c,v.copy(accent=a))});Text(a,Modifier.padding(top=12.dp))}}'
assert a in s
s=s.replace(a,'SettingChoice("Accent",v.accent,listOf("Default","Blue","Teal","Purple","Orange")){AppearancePrefs.save(c,v.copy(accent=it))}')
a='Text("Text size: "+v.scale+"%")\n    Slider(v.scale.toFloat(),{AppearancePrefs.save(c,v.copy(scale=it.toInt()))},valueRange=90f..120f,steps=5)'
assert a in s
s=s.replace(a,'SettingsSlider("Text size (%)","Adjust the application text size.",v.scale,90,120){AppearancePrefs.save(c,v.copy(scale=it))}')
p.write_text(s)
p=root/'ExtraPrefs.kt';s=p.read_text()
a='Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f));Switch(value,{value=it;ExtraPrefs.put(c,k,it)})}'
assert a in s
s=s.replace(a,'''Row(Modifier.fillMaxWidth().heightIn(min=48.dp).padding(horizontal=2.dp,vertical=2.dp),verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(12.dp))
        Switch(value,{value=it;ExtraPrefs.put(c,k,it)})
    }''')
p.write_text(s)
p=root/'UiOptions.kt';s=p.read_text().replace('ExtraToggle("Animate progress rings","ui_animation",true)','ExtraToggle("Animate progress rings","ui_animation",false)');p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 37' in s;p.write_text(s.replace('versionCode = 37','versionCode = 38').replace('versionName = "0.9.15.4"','versionName = "0.9.15.5"'))
