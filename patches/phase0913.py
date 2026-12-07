from pathlib import Path
import re
root=next(Path('source').rglob('MainActivity.kt')).parent
def edit(file,pairs):
 p=root/file;s=p.read_text()
 for a,b in pairs:
  assert a in s,(file,a[:100])
  s=s.replace(a,b,1)
 p.write_text(s)
edit('AppearanceOptions.kt',[
 ('else->if(isDark)Color(0xFF83CAFF) else Color(0xFF1765D6)','else->if(options.accent.matches(Regex("#[0-9A-Fa-f]{6}"))) Color(android.graphics.Color.parseColor(options.accent)) else if(isDark)Color(0xFF83CAFF) else Color(0xFF1765D6)'),
 ('onPrimary=if(isDark)Color.Black else Color.White','onPrimary=if(androidx.compose.ui.graphics.luminanceForBrand(accent)>0.179f)Color.Black else Color.White'),
 ('    Text("Text size: "+v.scale+"%")','''    var hex by remember(v.accent){mutableStateOf(if(v.accent.startsWith("#"))v.accent else "#1765D6")}
    OutlinedTextField(hex,{hex=it},label={Text("Custom HEX accent")},singleLine=true,isError=!hex.matches(Regex("#[0-9A-Fa-f]{6}")),modifier=Modifier.fillMaxWidth())
    TextButton(enabled=hex.matches(Regex("#[0-9A-Fa-f]{6}")),onClick={AppearancePrefs.save(c,v.copy(accent=hex.uppercase()))}){Text("Apply custom color")}
    Text("Text size: "+v.scale+"%")'''),
])
p=root/'AppearanceOptions.kt';s=p.read_text().replace('import androidx.compose.ui.graphics.Color','import androidx.compose.ui.graphics.Color\nimport androidx.compose.ui.graphics.luminance').replace('androidx.compose.ui.graphics.luminanceForBrand(accent)','accent.luminance()');p.write_text(s)
edit('MainActivity.kt',[
 ('        CustomizedAppearance(appearance) {\n        ModalNavigationDrawer','        CustomizedAppearance(appearance) {\n        val uiVersion by UiPrefs.version.collectAsState()\n        val nav=remember(uiVersion){UiPrefs.read(context)}\n        ModalNavigationDrawer'),
 ('gesturesEnabled = page != Page.Browser','gesturesEnabled = page != Page.Browser && nav.drawerGestures'),
 ('listOf("All downloads", "Active", "Paused", "Queued", "Completed", "Failed", "Torrents").forEachIndexed','if(nav.drawerFilters) listOf("All downloads", "Active", "Paused", "Queued", "Completed", "Failed", "Torrents").forEachIndexed'),
 ('NavigationDrawerItem(label={Text("Batch downloads")}','if(nav.drawerBatch) NavigationDrawerItem(label={Text("Batch downloads")}'),
 ('if(page==Page.Downloads) IconButton(onClick={searching=','if(page==Page.Downloads && nav.searchAction) IconButton(onClick={searching='),
 ('IconButton(onClick={page=Page.Browser})','if(nav.browserAction) IconButton(onClick={page=Page.Browser})'),
 ('}, floatingActionButton={if(page==Page.Downloads)','''}, bottomBar={
            if(nav.bottomNav) NavigationBar {
                listOf(Page.Downloads,Page.Browser,Page.Files,Page.Settings).filter{it==Page.Settings||it==Page.Downloads||it==Page.Browser&&nav.bottomBrowser||it==Page.Files&&nav.bottomFiles}.forEach{item->
                    NavigationBarItem(selected=page==item,onClick={page=item},icon={Icon(item.icon,item.title)},label={Text(item.title)})
                }
            }
        }, floatingActionButton={if(page==Page.Downloads && nav.addFab)'''),
 ('                AppearanceOptionsPanel()','                AppearanceOptionsPanel()\n                UiOptionsPanel()'),
 ('notice="DDownloader\\nVersion 0.9.8\\nby Muhammad Daud"','notice="DDownloader\\nVersion "+context.packageManager.getPackageInfo(context.packageName,0).versionName+"\\nby Muhammad Daud"'),
])
# Move customization outside the drawer so the editor and other dialogs use the same theme.
p=root/'MainActivity.kt';s=p.read_text()
a='        }\n        addMode?.let { mode ->'
assert a in s
s=s.replace(a,'        addMode?.let { mode ->',1)
# Retain the existing enclosing brace balance by closing after the final notice dialog.
i=s.index('        notice?.let')
j=s.index('\n}',i)
s=s[:j]+'\n        }'+s[j:]
# Apply a consistent base color even to screens outside the customized subtree.
s=s.replace('0xFFB5B0FF','0xFF83CAFF').replace('0xFF5145CD','0xFF1765D6')
p.write_text(s)
edit('LibraryPlayerActivity.kt',[('0xFFB5B0FF','0xFF83CAFF')])
edit('SettingsArchive.kt',[
 ('a.getString("accent") in listOf("Default","Blue","Teal","Purple","Orange")','(a.getString("accent") in listOf("Default","Blue","Teal","Purple","Orange")||a.getString("accent").matches(Regex("#[0-9A-Fa-f]{6}")))'),
 ('"General" to "awake",','"General" to "awake",\n        "Navigation" to "ui_drawer_gestures ui_drawer_filters ui_drawer_batch ui_search ui_browser ui_bottom ui_bottom_browser ui_bottom_files ui_fab ui_animation",'),
 ('private val boolKeys=("awake ','private val boolKeys=("ui_drawer_gestures ui_drawer_filters ui_drawer_batch ui_search ui_browser ui_bottom ui_bottom_browser ui_bottom_files ui_fab awake '),
])
edit('PremiumVisuals.kt',[
 ('Color(0xFF5145CD),Color(0xFF252663)','Color(0xFF1765D6),Color(0xFF0B426F)'),
 ('Color(0xFFB5B0FF)','Color(0xFF83CAFF)'),
 ('tween(400),label="progress"','tween(if(ExtraPrefs.bool(androidx.compose.ui.platform.LocalContext.current,"ui_animation",true))400 else 0),label="progress"'),
])
app=next(Path('source').rglob('app/build.gradle.kts')).parent
for resource in (app/'src/main/res').rglob('styles.xml'):
 resource.write_text(resource.read_text().replace('@drawable/ic_splash_animated','@drawable/dd_brand_icon').replace('@drawable/ic_splash','@drawable/dd_brand_icon'))
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text().replace('versionCode = 29','versionCode = 30').replace('versionName = "0.9.12"','versionName = "0.9.13"');p.write_text(s)
