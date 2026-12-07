from pathlib import Path
import re
import xml.etree.ElementTree as ET
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt'
s=p.read_text()
s=s.replace('Text("DDownloader", Modifier.padding(16.dp), style = MaterialTheme.typography.headlineSmall)','Column(Modifier.padding(16.dp)){Text("DDownloader",style=MaterialTheme.typography.headlineSmall);Text("by Muhammad Daud",style=MaterialTheme.typography.labelSmall)}')
s=s.replace('else Text(if(page==Page.Downloads || page==Page.Home) "DDownloader" else page.title)','else if(page==Page.Downloads || page==Page.Home) Column { Text("DDownloader"); Text("by Muhammad Daud",style=MaterialTheme.typography.labelSmall) } else Text(page.title)')
s=s.replace('notice="DDownloader 0.9.6 — Download manager"','notice="DDownloader\\nVersion 1.0 (release candidate)\\nby Muhammad Daud"')
s=s.replace('Text("DDownloader 0.9.6")','Text("DDownloader 1.0 (release candidate)");Text("by Muhammad Daud")')
p.write_text(s)
p=root/'AppearanceOptions.kt'
s=p.read_text().replace('else->null','else->if(isDark)Color(0xFF83CAFF) else Color(0xFF1765D6)')
p.write_text(s)
app=next(Path('source').rglob('app/build.gradle.kts')).parent
res=app/'src/main/res'
d=res/'drawable'
d.mkdir(parents=True,exist_ok=True)
(d/'dd_brand_icon.xml').write_text('''<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt" android:width="108dp" android:height="108dp" android:viewportWidth="1024" android:viewportHeight="1024">
<path android:pathData="M190,0 H834 Q1024,0 1024,190 V834 Q1024,1024 834,1024 H190 Q0,1024 0,834 V190 Q0,0 190,0 Z">
<aapt:attr name="android:fillColor"><gradient android:type="linear" android:startX="512" android:startY="0" android:endX="512" android:endY="1024" android:startColor="#245CDD" android:endColor="#0EA5DC"/></aapt:attr>
</path>
<path android:fillColor="#FFFFFF" android:pathData="M432,486 V321 A80,80 0,0 1,592 321 V486 H763 L512,732 L261,486 Z"/>
<path android:fillColor="#FFFFFF" android:pathData="M312,814 H712 A41,41 0,0 1,712 896 H312 A41,41 0,0 1,312 814 Z"/>
</vector>''')
manifest=app/'src/main/AndroidManifest.xml'
s=manifest.read_text()
ns='http://schemas.android.com/apk/res/android'
ET.register_namespace('android',ns)
tree=ET.ElementTree(ET.fromstring(s))
application=tree.getroot().find('application')
assert application is not None
application.set('{'+ns+'}icon','@drawable/dd_brand_icon')
application.set('{'+ns+'}roundIcon','@drawable/dd_brand_icon')
tree.write(manifest,encoding='unicode',xml_declaration=True)
p=app/'build.gradle.kts'
s=p.read_text().replace('versionCode = 17','versionCode = 18').replace('versionName = "0.9.6"','versionName = "1.0-rc1"')
p.write_text(s)

# Public Android identity; keep Kotlin namespace unchanged for compatibility.
s=p.read_text()
assert 'applicationId = "com.ddownloader.app"' in s
p.write_text(s.replace('applicationId = "com.ddownloader.app"', 'applicationId = "tech.ddowloader.tech"'))
