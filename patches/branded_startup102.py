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
edit('import kotlinx.coroutines.flow.catch','import kotlinx.coroutines.flow.catch\nimport kotlinx.coroutines.flow.first')
edit('        if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),41)\n', '')
edit('''        setContent {
            LaunchedEffect(Unit){ if(packageName=="tech.ddowloader.www") OfficialUpdates.schedule(this@MainActivity) }
            // The platform splash already displays our brand. Render real app content as soon as ready.
            DDownloader(sharedBrowserLink)
        }''', '''        val normalLaunch = intent?.action == android.content.Intent.ACTION_MAIN
        setContent {
            var showingBrand by rememberSaveable { mutableStateOf(normalLaunch && savedInstanceState == null) }
            if (showingBrand) {
                BrandedStartup102()
                LaunchedEffect(Unit) {
                    val bars = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                    bars.isAppearanceLightStatusBars = true
                    bars.isAppearanceLightNavigationBars = true
                    // Start the brief presentation only after a Compose frame is ready.
                    withFrameNanos { }
                    kotlinx.coroutines.delay(1050)
                    showingBrand = false
                }
            } else {
                DDownloader(sharedBrowserLink)
                LaunchedEffect(Unit) {
                    if(packageName=="tech.ddowloader.www") OfficialUpdates.schedule(this@MainActivity)
                    // Let the real dashboard draw before showing any permission UI.
                    if(normalLaunch) {
                        withFrameNanos { }
                        withFrameNanos { }
                        kotlinx.coroutines.delay(250)
                        lifecycle.currentStateFlow.first { it.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) }
                        if (android.os.Build.VERSION.SDK_INT >= 33 &&
                            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            val prefs = getSharedPreferences("startup_permissions", MODE_PRIVATE)
                            if (!prefs.getBoolean("notification_requested", false)) {
                                prefs.edit().putBoolean("notification_requested", true).apply()
                                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 41)
                            }
                        }
                    }
                }
            }
        }''')
assert s.count("requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 41)") == 1
assert s.index("BrandedStartup102()") < s.index("DDownloader(sharedBrowserLink)") < s.index("requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 41)")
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
    p.write_text(s)
    ET.parse(p)
print("Branded startup overlay, post-dashboard notifications, and transparent inset launcher icon")
