from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt';s=p.read_text()
a='        installSplashScreen()'
assert s.count(a)==1
s=s.replace(a,'''        val splashStarted=android.os.SystemClock.elapsedRealtime()
        val startupSplash=installSplashScreen()
        startupSplash.setKeepOnScreenCondition {
            android.os.SystemClock.elapsedRealtime()-splashStarted < 2000L
        }''',1)
p.write_text(s)
# Retain the exact branded drawable already installed by original_brand.py.
app=next(Path('source').rglob('app/build.gradle.kts')).parent
assert (app/'src/main/res/drawable-nodpi/dd_brand_original.webp').is_file()
p=app/'build.gradle.kts';s=p.read_text()
assert 'versionCode = 57' in s and 'versionName = "0.9.30.1"' in s
p.write_text(s.replace('versionCode = 57','versionCode = 58').replace('versionName = "0.9.30.1"','versionName = "0.9.30.2"'))
