from pathlib import Path
import shutil
import xml.etree.ElementTree as ET

root = next(Path("source").rglob("MainActivity.kt")).parent
main = root.parents[3].parent / "main"
p = root / "MainActivity.kt"
s = p.read_text()
def edit(old, new):
    global s
    assert s.count(old) == 1, (old[:100], s.count(old))
    s = s.replace(old, new, 1)
edit('import androidx.compose.ui.Modifier','import androidx.compose.ui.Modifier\nimport androidx.compose.ui.input.pointer.pointerInput')
edit('        installSplashScreen()\n        super.onCreate(savedInstanceState)', '''        val platformSplash = installSplashScreen()
        super.onCreate(savedInstanceState)
        platformSplash.setOnExitAnimationListener { it.remove() }''')
edit('        if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),41)\n', '')
edit('''        setContent {
            LaunchedEffect(Unit){ if(packageName=="tech.ddowloader.www") OfficialUpdates.schedule(this@MainActivity) }
            // The platform splash already displays our brand. Render real app content as soon as ready.
            DDownloader(sharedBrowserLink)
        }''', '''        val normalLaunch = intent?.action == android.content.Intent.ACTION_MAIN
        setContent {
            var showingBrand by rememberSaveable { mutableStateOf(normalLaunch && savedInstanceState == null) }
            // Keep the original app composition alive throughout the splash. Removing the
            // visual overlay must not create, destroy, or reinitialize the dashboard.
            Box(Modifier.fillMaxSize()) {
                DDownloader(sharedBrowserLink)
                if (showingBrand) {
                    Box(Modifier.fillMaxSize().pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent().changes.forEach { it.consume() }
                            }
                        }
                    }) {
                        BrandedStartup102()
                    }
                    LaunchedEffect(Unit) {
                        val bars = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                        bars.isAppearanceLightStatusBars = true
                        bars.isAppearanceLightNavigationBars = true
                        withFrameNanos { }
                        kotlinx.coroutines.delay(1050)
                        showingBrand = false
                    }
                }
            }
            LaunchedEffect(showingBrand) {
                if (!showingBrand && packageName=="tech.ddowloader.www") OfficialUpdates.schedule(this@MainActivity)
            }
        }''')
assert s.count("DDownloader(sharedBrowserLink)") == 1
assert s.index("DDownloader(sharedBrowserLink)") < s.index("if (showingBrand)") < s.index("BrandedStartup102()")
assert "requestPermissions(" not in s
p.write_text(s)
shutil.copyfile("patches/BrandedStartup102.kt", root / "BrandedStartup102.kt")
res = main / "res"
manifest = main / "AndroidManifest.xml"
s = manifest.read_text()
assert s.count('@drawable/dd_brand_original') == 2
s = s.replace('@drawable/dd_brand_original', '@drawable/dd_launcher_clear')
manifest.write_text(s)
ET.parse(manifest)
# A transparent inset drawable, not an adaptive icon with an opaque white plate.
launcher = res / "drawable/dd_launcher_clear.xml"
launcher.write_text('''<inset xmlns:android="http://schemas.android.com/apk/res/android"
    android:drawable="@drawable/dd_brand_original" android:inset="10%" />
''')
ET.parse(launcher)
for folder in ("values", "values-v27", "values-v31"):
    p = res / folder / "styles.xml"
    s = p.read_text()
    assert s.count('<item name="windowSplashScreenBackground">#FFFFFF</item>') == 1
    s = s.replace('<item name="windowSplashScreenBackground">#FFFFFF</item>',
                  '<item name="windowSplashScreenBackground">#F4F9FF</item>')
    assert s.count("@drawable/dd_blue_splash") == 1
    s = s.replace("@drawable/dd_blue_splash", "@drawable/dd_startup_blank")
    s = s.replace('<item name="windowSplashScreenAnimationDuration">280</item>', '')
    p.write_text(s)
    ET.parse(p)
# Android's required starting window is a color-matched handoff, not a second logo.
blank = res / "drawable/dd_startup_blank.xml"
blank.write_text('''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:fillColor="#00000000" android:pathData="M0,0 H108 V108 H0 Z"/>
</vector>
''')
ET.parse(blank)
settings = root / "Settings102.kt"
settings_text = settings.read_text()
assert "Android notification settings" in settings_text
print("Single branded overlay with stable dashboard, matched native window and notification controls in Settings")
