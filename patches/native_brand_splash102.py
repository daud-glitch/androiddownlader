from pathlib import Path
import shutil
import xml.etree.ElementTree as ET

root=next(Path("source").rglob("MainActivity.kt")).parent
main=root.parents[3].parent/"main"
p=root/"MainActivity.kt"
s=p.read_text()
old='        if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),41)'
assert s.count(old)==1
s=s.replace(old,'        val brandLaunch = savedInstanceState == null && intent?.action == android.content.Intent.ACTION_MAIN')
anchor='        StartupMetricsSprint3.observe(this,activityStarted)'
assert s.count(anchor)==1
s=s.replace(anchor,'''        if (brandLaunch) NativeBrandSplash102.show(this) {
            window.decorView.post {
                if (!isFinishing && !isDestroyed &&
                    lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) &&
                    android.os.Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 41)
                }
            }
        }
'''+anchor)
assert s.count('DDownloader(sharedBrowserLink)')==1
assert s.index('DDownloader(sharedBrowserLink)') < s.index('NativeBrandSplash102.show(this)') < s.index('requestPermissions(')
p.write_text(s)
shutil.copyfile("patches/NativeBrandSplash102.kt",root/"NativeBrandSplash102.kt")
# Match the mandatory platform starting window with the custom canvas without a second logo.
res=main/"res"
for folder in ("values","values-v27","values-v31"):
    f=res/folder/"styles.xml"
    text=f.read_text()
    assert text.count("@drawable/dd_blue_splash")==1
    text=text.replace("@drawable/dd_blue_splash","@drawable/dd_native_handoff102").replace('<item name="windowSplashScreenBackground">#FFFFFF</item>','<item name="windowSplashScreenBackground">#F4F9FF</item>').replace('<item name="windowSplashScreenAnimationDuration">280</item>','')
    f.write_text(text)
    ET.parse(f)
f=res/"drawable/dd_native_handoff102.xml"
f.write_text('''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:fillColor="#00000000" android:pathData="M0,0 H108 V108 H0 Z"/>
</vector>
''')
ET.parse(f)
print("Native brand layer added after unchanged Compose dashboard, notification requested after brand removal; launcher manifest unchanged.")
