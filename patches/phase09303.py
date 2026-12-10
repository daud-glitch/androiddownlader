from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt';s=p.read_text()
# The native splash can be skipped on warm starts. Display an actual Compose frame on activity creation.
a='''        val splashStarted=android.os.SystemClock.elapsedRealtime()
        val startupSplash=installSplashScreen()
        startupSplash.setKeepOnScreenCondition {
            android.os.SystemClock.elapsedRealtime()-splashStarted < 2000L
        }'''
assert a in s
s=s.replace(a,'        installSplashScreen()',1)
a='setContent { DDownloader() }'
assert a in s
s=s.replace(a,'''setContent {
            var showStartup by remember { mutableStateOf(savedInstanceState==null) }
            if(showStartup){
                StartupScreen032()
                LaunchedEffect(Unit){
                    withFrameNanos{}
                    kotlinx.coroutines.delay(1500L)
                    showStartup=false
                }
            }else DDownloader()
        }''',1)
a='    var fileType by rememberSaveable{mutableStateOf("Everything")}'
assert a in s
s=s.replace(a,a+'''
    var drawerExpanded by rememberSaveable{mutableStateOf(false)}
''',1)
a='ModalDrawerSheet(modifier=Modifier.widthIn(max=320.dp),drawerContainerColor=MaterialTheme.colorScheme.surface)'
assert a in s
s=s.replace(a,'''ModalDrawerSheet(modifier=Modifier.requiredWidth((androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp * if(drawerExpanded)1f else 0.7f).dp).fillMaxHeight(),drawerContainerColor=MaterialTheme.colorScheme.surface,drawerShape=RoundedCornerShape(0.dp))''',1)
a='                    DrawerBrand()'
assert a in s
s=s.replace(a,'''                    Row(Modifier.fillMaxWidth().padding(horizontal=2.dp),verticalAlignment=Alignment.CenterVertically){
                        Text("Menu",Modifier.weight(1f).padding(start=8.dp),style=MaterialTheme.typography.titleMedium)
                        IconButton(onClick={drawerExpanded=!drawerExpanded}){Icon(if(drawerExpanded)Icons.Default.FullscreenExit else Icons.Default.Fullscreen,if(drawerExpanded)"Collapse sidebar" else "Expand sidebar")}
                        IconButton(onClick={scope.launch{drawer.close()}}){Icon(Icons.Default.Close,"Close sidebar")}
                    }
                    if(drawerExpanded)DrawerBrand()
                    HorizontalDivider()''',1)
# Reset to half-width only after the drawer is completely closed.
a='        ModalNavigationDrawer(drawerState = drawer,'
assert a in s
s=s.replace(a,'''        LaunchedEffect(drawer.currentValue,drawer.targetValue){
            if(drawer.currentValue==DrawerValue.Closed&&drawer.targetValue==DrawerValue.Closed)drawerExpanded=false
        }
'''+a,1)
p.write_text(s)
p=root/'PremiumDrawer.kt';s=p.read_text().replace('horizontalArrangement=Arrangement.spacedBy(12.dp)){\n            Icon(icon','horizontalArrangement=Arrangement.spacedBy(6.dp)){\n            Icon(icon',1).replace('Text(title,modifier=Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium','Text(title,modifier=Modifier.weight(1f),maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,style=MaterialTheme.typography.bodyMedium',1);p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 58' in s;p.write_text(s.replace('versionCode = 58','versionCode = 60').replace('versionName = "0.9.30.2"','versionName = "0.9.30.4"'))

# Android 12+ always draws a system startup window. Give it the same navy
# background and a transparent icon so only Compose displays the branded logo.
# The launcher icon and original WebP are unchanged.
import re
app=next(Path('source').rglob('app/build.gradle.kts')).parent
res=app/'src/main/res'
drawable=res/'drawable'
drawable.mkdir(exist_ok=True)
(drawable/'dd_startup_clear.xml').write_text("""<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <path android:fillColor="#00000000" android:pathData="M0,0 L108,0 L108,108 L0,108 Z"/>
</vector>
""")
icon_count=0
for theme in res.rglob('*.xml'):
    if not theme.parent.name.startswith('values'):
        continue
    text=theme.read_text()
    if 'windowSplashScreenAnimatedIcon' not in text:
        continue
    text,n=re.subn(r'(<item\\s+name="(?:android:)?windowSplashScreenAnimatedIcon"\\s*>)[^<]*(</item>)',r'\\g<1>@drawable/dd_startup_clear\\g<2>',text)
    icon_count+=n
    text=re.sub(r'(<item\\s+name="(?:android:)?windowSplashScreenBackground"\\s*>)[^<]*(</item>)',r'\\g<1>#0A101B\\g<2>',text)
    text=re.sub(r'(<item\\s+name="(?:android:)?windowSplashScreenIconBackgroundColor"\\s*>)[^<]*(</item>)',r'\\g<1>#0A101B\\g<2>',text)
    theme.write_text(text)
assert icon_count>0, 'Native splash icon resource not found'
