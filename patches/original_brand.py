from pathlib import Path
import shutil
import hashlib
root=next(Path('source').rglob('MainActivity.kt')).parent
app=next(Path('source').rglob('app/build.gradle.kts')).parent
asset=Path('patches/DDownloader.webp')
res=app/'src/main/res'
if asset.is_file():
    data=asset.read_bytes()
    assert data[:4]==b'RIFF' and data[8:12]==b'WEBP', 'Invalid WebP logo'
    target=res/'drawable-nodpi'
    target.mkdir(exist_ok=True)
    shutil.copyfile(asset,target/'dd_brand_original.webp')
    assert hashlib.sha256(data).digest()==hashlib.sha256((target/'dd_brand_original.webp').read_bytes()).digest()
    manifest=app/'src/main/AndroidManifest.xml'
    manifest.write_text(manifest.read_text().replace('@drawable/dd_brand_icon','@drawable/dd_brand_original'))
    for p in res.rglob('styles.xml'):
        p.write_text(p.read_text().replace('@drawable/dd_brand_icon','@drawable/dd_brand_original'))
    icon='dd_brand_original'
else:
    print('Original WebP missing; retaining existing vector fallback')
    icon='dd_brand_icon'
p=root/'SettingsArchive.kt'
s=p.read_text()
anchor='    Text("DDownloader",style=MaterialTheme.typography.headlineSmall);Text("by Muhammad Daud")'
assert anchor in s
s=s.replace(anchor, '    androidx.compose.foundation.Image(painter=androidx.compose.ui.res.painterResource(R.drawable.'+icon+'),contentDescription="DDownloader logo",modifier=Modifier.size(96.dp))\n'+anchor,1)
p.write_text(s)
