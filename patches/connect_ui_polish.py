from pathlib import Path
import shutil
import xml.etree.ElementTree as ET

root=next(Path("source").rglob("MainActivity.kt")).parent
main=root/"MainActivity.kt"
s=main.read_text()
old="            ModalDrawerSheet(modifier=Modifier.widthIn(max=320.dp),drawerContainerColor=MaterialTheme.colorScheme.surface){"
new="""            val windowWidth=androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
            val drawerWidth=ConnectUiPolishRules.drawerWidth(windowWidth).dp
            ModalDrawerSheet(modifier=Modifier.width(drawerWidth),drawerContainerColor=MaterialTheme.colorScheme.surface){"""
assert s.count(old)==1
main.write_text(s.replace(old,new,1))
res=root.parents[3].parent/"main/res"
assert res.is_dir()
# Native Android splash masks its icon. Keep every important mark inside the central safe circle.
# No custom blocking screen or artificial startup delay.
art='''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <!-- A soft connection ring and small network nodes. -->
    <path android:strokeColor="#C7E2F5" android:strokeWidth="1.7"
        android:pathData="M54,21 A33,33 0,1 1,54 87 A33,33 0,1 1,54 21"/>
    <path android:strokeColor="#25A9E0" android:strokeWidth="2.1" android:strokeLineCap="round"
        android:pathData="M21.2,50.4 A33,33 0,0 1,40,24.1 M68,83.9 A33,33 0,0 0,85.5,63.6"/>
    <path android:fillColor="#4C93ED" android:pathData="M35,28 A3,3 0,1 0,35 34 A3,3 0,1 0,35 28Z"/>
    <path android:fillColor="#1DC8BB" android:pathData="M76,73 A3,3 0,1 0,76 79 A3,3 0,1 0,76 73Z"/>
    <!-- Signature download tile, using an original blue-to-teal gradient. -->
    <path android:pathData="M42,31 H66 Q77,31 77,42 V66 Q77,77 66,77 H42 Q31,77 31,66 V42 Q31,31 42,31 Z">
        <aapt:attr name="android:fillColor">
            <gradient android:type="linear" android:startX="34" android:startY="32" android:endX="75" android:endY="77">
                <item android:offset="0" android:color="#2856D9"/>
                <item android:offset="0.55" android:color="#137EDC"/>
                <item android:offset="1" android:color="#00B9C8"/>
            </gradient>
        </aapt:attr>
    </path>
    <!-- Subtle globe: meridian and latitude curves, behind the arrow. -->
    <path android:strokeColor="#FFFFFF" android:strokeAlpha="0.24" android:strokeWidth="1.1"
        android:pathData="M54,36 A18,18 0,1 1,54 72 A18,18 0,1 1,54 36 M54,36 C44,44 44,64 54,72 C64,64 64,44 54,36 M37,54 H71 M40,44 Q54,49 68,44 M40,64 Q54,59 68,64"/>
    <group android:name="download_arrow" android:pivotX="54" android:pivotY="54">
        <path android:strokeColor="#FFFFFF" android:strokeWidth="4.6" android:strokeLineCap="round" android:strokeLineJoin="round"
            android:pathData="M54,42 V59 M46.5,52.5 L54,60 L61.5,52.5 M44,66 H64"/>
    </group>
    <!-- Small Wi-Fi signal, safely inside the circular icon crop. -->
    <path android:strokeColor="#188ECF" android:strokeWidth="1.7" android:strokeLineCap="round"
        android:pathData="M66,29.5 Q72,24.5 78,29.5 M68,32 Q72,29 76,32 M71.5,34.5 H72.5"/>
    <!-- A small transferable document at the opposite side. -->
    <path android:fillColor="#F8FCFF" android:strokeColor="#1085C7" android:strokeWidth="1.4" android:strokeLineJoin="round"
        android:pathData="M28,66 H33 L37,70 V77 H28 Z M33,66 V70 H37 M30.5,73 H34.5 M30.5,75.5 H34.5"/>
</vector>'''
(res/"drawable/dd_connect_splash_art.xml").write_text(art)
# Static fallback for Android 8–11; subtle native animation on Android 12+.
(res/"drawable/dd_connect_splash.xml").write_text('''<inset xmlns:android="http://schemas.android.com/apk/res/android"
    android:drawable="@drawable/dd_connect_splash_art" android:inset="0dp"/>''')
(res/"drawable-v31/dd_connect_splash.xml").write_text('''<animated-vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:drawable="@drawable/dd_connect_splash_art">
    <target android:name="download_arrow" android:animation="@animator/dd_connect_splash_arrow"/>
</animated-vector>''')
(res/"animator/dd_connect_splash_arrow.xml").write_text('''<set xmlns:android="http://schemas.android.com/apk/res/android" android:ordering="together">
    <objectAnimator android:propertyName="scaleX" android:valueFrom="0.8" android:valueTo="1" android:duration="280" android:valueType="floatType"/>
    <objectAnimator android:propertyName="scaleY" android:valueFrom="0.8" android:valueTo="1" android:duration="280" android:valueType="floatType"/>
</set>''')
for p in [res/"values/styles.xml",res/"values-v31/styles.xml"]:
    s=p.read_text()
    assert s.count("@drawable/dd_splash_sprint2")==1
    s=s.replace("@drawable/dd_splash_sprint2","@drawable/dd_connect_splash").replace(">400</item>",">280</item>")
    # Light system bar icons were unreadable on the pale startup canvas.
    bar_items='<item name="android:windowLightStatusBar">true</item>'
    if p.parent.name=="values-v31":
        bar_items+='<item name="android:windowLightNavigationBar">true</item>'
    s=s.replace('<item name="windowSplashScreenBackground">',bar_items+'<item name="windowSplashScreenBackground">')
    p.write_text(s)
    ET.parse(p)
# Light navigation-bar appearance is only available from Android API 27.
# Preserve Android 8.0 (API 26) support without suppressing lint.
v27=res/"values-v27"
v27.mkdir(exist_ok=True)
p=v27/"styles.xml"
assert not p.exists(),p
base=(res/"values/styles.xml").read_text()
p.write_text(base.replace('<item name="windowSplashScreenBackground">','<item name="android:windowLightNavigationBar">true</item><item name="windowSplashScreenBackground">'))
ET.parse(p)
for p in [res/"drawable/dd_connect_splash_art.xml",res/"drawable/dd_connect_splash.xml",res/"drawable-v31/dd_connect_splash.xml",res/"animator/dd_connect_splash_arrow.xml"]:
    ET.parse(p)
shutil.copyfile("patches/ConnectUiPolishRules.kt",root/"ConnectUiPolishRules.kt")
test=root.parents[3].parent/"test/java/com/ddownloader/app"
test.mkdir(parents=True,exist_ok=True)
shutil.copyfile("tests/ConnectUiPolishRulesTest.kt",test/"ConnectUiPolishRulesTest.kt")
print("Connect UI polish applied; native splash XML parsed")
