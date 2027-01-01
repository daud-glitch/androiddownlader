"""Play-only overlay; never apply to the website APK."""
from pathlib import Path
import re, shutil, xml.etree.ElementTree as ET
root=next(Path("source").rglob("MainActivity.kt")).parent
shutil.copy2(Path("patches/PlayUpdates103.kt"), root/"OfficialUpdates.kt")
build=next(Path("source").rglob("app/build.gradle.kts"))
s=build.read_text()
for field,v in (("compileSdk",36),("targetSdk",36),("versionCode",72)):
    s,n=re.subn(r"\b"+field+r"\s*=\s*\d+",f"{field} = {v}",s,count=1)
    assert n==1,field
build.write_text(s)
android="http://schemas.android.com/apk/res/android"
tools="http://schemas.android.com/tools"
ET.register_namespace("android",android)
ET.register_namespace("tools",tools)
a="{"+android+"}"
t="{"+tools+"}"
manifest=build.parent/"src/main/AndroidManifest.xml"
tree=ET.parse(manifest); m=tree.getroot()
for child in list(m):
    if child.tag.startswith("uses-permission") and child.get(a+"name")=="android.permission.REQUEST_INSTALL_PACKAGES":
        m.remove(child)
ET.SubElement(m,"uses-permission",{a+"name":"android.permission.REQUEST_INSTALL_PACKAGES",t+"node":"remove"})
app=m.find("application")
for child in list(app):
    if child.tag=="provider" and "OfficialUpdateFileProvider" in child.get(a+"name",""):
        app.remove(child)
tree.write(manifest,encoding="utf-8",xml_declaration=True)
print("Play-only overlay: API 36, versionCode 72, Google Play updates only.")
