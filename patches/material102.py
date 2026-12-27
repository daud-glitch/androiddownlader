"""Install the verified Material 3 / Connect source overlay after the existing 1.0.1 patch chain.

The legacy source archive, engine, application ID for release, and prior patches remain untouched.
"""
from pathlib import Path
import hashlib
import shutil
import re
import sys

production = sys.argv[1:] == ["--production"]
assert not sys.argv[1:] or production, "Only --production is supported"

root = next(Path("source").rglob("MainActivity.kt")).parent
overlay = Path("patches/material102")
expected = {
    "MainActivity.kt": "6549888b3e9237f3d12c446c769d75bd8c6b9296bdf5b6ef7f5dc63ee95b92ca",
    "AppearanceOptions.kt": "468e77f35ec7674a352db02f73141b051e58488b064b5a7c86d7d7aa52f67f0c",
    "RemoteConnect031.kt": "d6e591d162fd6c5101f8effdd1afe1847f6adfa7f799327173255460150c9fef",
    "Browser.kt": "a13080a4502e631b3e49dc9255ee4d0865a72fb8131876ac6ef0bf90888e9f3f",
    "UiOptions.kt": "8b5d643c86fc6321c1bd70c81cf95306a70944b306c60eccb39fe7bf166bb4b6",
    "AdvancedDownloadEditor.kt": "a273757a52faa96bd48ee2bd9b4ee957dfbaf9a6157ec6895a9525ab5687576b",
    "BrowserOptions.kt": "54d4aaa965215efa64440629b13c33eb3e4b909d1352004b8a322f4cd82ca0ad",
    "PlayerScheduleAlerts.kt": "67747f27ee7b5589083d7d3ab4285c193051539158927f89daa0e6c68786f2ff",
    "MediaDefaults.kt": "084266a57d4fa534da8eb8f87d0eda9d51d2b000838a39b8aba379f7dec1e054",
    "FileLibrary.kt": "c3e51b6153cefe1a411a5f05f61d32c33207ec4c3a783a0a05836aa5d694feea",
    "SettingsArchive.kt": "6f4618d71942b314166c1b1f351abd62a59bd35588d525a4d066ab23a0b42e8d",
}
for name, digest in expected.items():
    p = root / name
    assert hashlib.sha256(p.read_bytes()).hexdigest() == digest, f"Baseline changed: {name}. Rebase the overlay explicitly."
for name in (*expected, "Material102.kt", "ConnectTransfers102.kt", "Settings102.kt"):
    shutil.copyfile(overlay / name, root / name)
project=next(Path("source").rglob("app/build.gradle.kts")).parent.parent
test=project/"app/src/test/java/com/ddownloader/app/Connect102Test.kt"
test.parent.mkdir(parents=True,exist_ok=True)
shutil.copyfile("tests/Connect102Test.kt",test)
build=project/"app/build.gradle.kts"
code=build.read_text()
code,n=re.subn(r"versionCode\s*=\s*\d+","versionCode = 70",code,count=1);assert n==1
code,n=re.subn(r'versionName\s*=\s*"[^"]+"','versionName = "1.0.2"',code,count=1);assert n==1
# Development builds still use a side-by-side identity; production preserves the public package and label.
needle='buildTypes { getByName("release") { isMinifyEnabled = false } }'
assert needle in code
if not production:
    code=code.replace(needle,'buildTypes { getByName("debug") { applicationIdSuffix = ".dev" }; getByName("release") { isMinifyEnabled = false } }',1)
build.write_text(code)
manifest=project/"app/src/main/AndroidManifest.xml"
content=manifest.read_text()
assert 'android:label="DDownloader"' in content
if not production:
    manifest.write_text(content.replace('android:label="DDownloader"','android:label="DDownloader Dev"',1))
assert 'applicationId = "tech.ddowloader.www"' in code
print("Material 3 / Connect 1.0.2 "+("production source ready" if production else "side-by-side development source ready"))
