from pathlib import Path
import shutil
root=next(Path("source").rglob("MainActivity.kt")).parent
def edit(name, changes):
    p=root/name
    s=p.read_text()
    for old,new,count in changes:
        assert s.count(old)==count,(name,old[:100],s.count(old),count)
        s=s.replace(old,new)
    p.write_text(s)
edit("MainActivity.kt",[
 ('''            val pendingDuringStartup by sharedBrowserLink.collectAsState()
            var showStartup by remember { mutableStateOf(savedInstanceState==null && sharedBrowserLink.value.isEmpty()) }
            LaunchedEffect(pendingDuringStartup) { if (pendingDuringStartup.isNotEmpty()) showStartup = false }
            if(showStartup){
                StartupScreen032()
                LaunchedEffect(Unit){
                    withFrameNanos{}
                    kotlinx.coroutines.delay(1500L)
                    showStartup=false
                }
            }else DDownloader(sharedBrowserLink)''','''            // The platform splash already displays our brand. Render real app content as soon as ready.
            DDownloader(sharedBrowserLink)''',1),
 ('    val colors = remember(context,dark,settings.theme,dynamic) { materialColors102(context,dark,settings.theme=="AMOLED",dynamic) }',
  '''    val colors = remember(context,dark,settings.theme,dynamic) { materialColors102(context,dark,settings.theme=="AMOLED",dynamic) }
    SideEffect {
        (context as? android.app.Activity)?.let { activity ->
            val controller=androidx.core.view.WindowCompat.getInsetsController(activity.window,activity.window.decorView)
            controller.isAppearanceLightStatusBars=!dark
            controller.isAppearanceLightNavigationBars=!dark
        }
    }''',1),
 ('icon={Icon(item.icon,null)}','icon={PolishIconSprint2(item.icon,item.name)}',5),
 ('if(tasks.isEmpty())"Add a download to get started."','if(tasks.isEmpty())"Tap New download or share a file link from your browser."',1),
])
edit("Material102.kt",[
 ('background=Color(0xFFF3F6FB),onBackground=Color(0xFF101E32)','background=Color(0xFFF5F8FD),onBackground=Color(0xFF101E32)',1),
 ('surfaceVariant=Color(0xFFE9EFF7)','surfaceVariant=Color(0xFFE7EEF8)',1),
 ('    val queued=tasks.count{it.state=="Queued"}','    val queued=tasks.count{it.state=="Queued"}\n    val completed=tasks.count{it.state=="Completed"}',1),
 ('Text("$active active  ·  $queued queued",style=MaterialTheme.typography.bodySmall,color=scheme.onPrimaryContainer)',
  'Text("$active active  ·  $queued queued  ·  $completed completed",style=MaterialTheme.typography.bodySmall,color=scheme.onPrimaryContainer)',1),
 ('''                    Box(Modifier.size(44.dp).background(colors.surfaceVariant,RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){
                        Icon(classicIcon(ClassicRules.type(t.name)),null,tint=colors.primary)
                    }''','''                    PolishIconSprint2(classicIcon(ClassicRules.type(t.name)),LibraryRules.category(t.name),true)''',1),
])
edit("Settings102.kt",[
 ('''            Surface(color=MaterialTheme.colorScheme.secondaryContainer,shape=RoundedCornerShape(12.dp)){
                Icon(item.icon,null,Modifier.padding(10.dp).size(22.dp),tint=MaterialTheme.colorScheme.onSecondaryContainer)
            }''','''            PolishIconSprint2(item.icon,item.id,true)''',1),
 ('            SettingsGroup102("Start page and search"){BrowserOptionsPanel()}','            SettingsGroup102("Browser integration"){BrowserHandoffHelpSprint2()}\n            SettingsGroup102("Start page and search"){BrowserOptionsPanel()}',1),
 ('"about"->SettingsGroup102("App information"){AboutDetailsPanel()}','"about"->AboutSprint2()',1),
])
# Replace the previous transparent native splash with a padded original brand image.
res=root.parents[3].parent/"main/res"
assert res.is_dir(),res
drawable=res/"drawable/dd_splash_sprint2.xml"
drawable.write_text('''<inset xmlns:android="http://schemas.android.com/apk/res/android"
    android:drawable="@drawable/dd_brand_original" android:inset="24dp" />
''')
for path in [res/"values/styles.xml",res/"values-v31/styles.xml"]:
    s=path.read_text()
    assert "@drawable/dd_startup_clear" in s
    s=s.replace("@drawable/dd_startup_clear","@drawable/dd_splash_sprint2").replace("#0A101B","#F5F8FD")
    if path.parent.name=="values":
        s=s.replace('name="android:windowLightStatusBar">false','name="android:windowLightStatusBar">true')
    path.write_text(s)
for name in ["PolishPaletteSprint2.kt","PolishVisualSprint2.kt"]:
    shutil.copyfile(Path("patches")/name,root/name)
original=root/"CaptureFormatsSprint.kt"
assert "fun CaptureFormatsPanel()" in original.read_text()
shutil.copyfile("patches/CaptureFormatsCompactSprint2.kt",original)
test=root.parents[3].parent/"test/java/com/ddownloader/app"
test.mkdir(parents=True,exist_ok=True)
shutil.copyfile("tests/PolishPaletteSprint2Test.kt",test/"PolishPaletteSprint2Test.kt")
print("Sprint 2 visual polish applied")
