"""Experimental authorized social media resolver. Apply only after Play 1.0.3 overlay."""
from pathlib import Path
import re, shutil
root=next(Path("source").rglob("MainActivity.kt")).parent
project=next(Path("source").rglob("app/build.gradle.kts")).parent
base=Path("patches")
shutil.copy2(base/"SocialMedia104.kt",root/"SocialMedia104.kt")
test=project/"src/test/java/com/ddownloader/app/SocialMedia104Test.kt"
test.parent.mkdir(parents=True,exist_ok=True)
shutil.copy2(base/"SocialMedia104Test.kt",test)
build=project/"build.gradle.kts"
s=build.read_text()
assert 'versionCode = 72' in s and 'versionName = "1.0.3"' in s
s=s.replace('versionCode = 72','versionCode = 73',1).replace('versionName = "1.0.3"','versionName = "1.0.4"',1)
s=s.replace('applicationIdSuffix = ".qa103"','applicationIdSuffix = ".qa104"')
s,n=re.subn(r'\bdependencies\s*\{','dependencies {\n    implementation("dev.ffmpegkit-maintained:yt-dlp-android:2.0.2")',s,count=1)
assert n==1
# This embedded Python engine has no 32-bit Android binaries.
assert 'android {' in s
s += '\nandroid { defaultConfig { ndk { abiFilters.clear(); abiFilters.addAll(listOf("arm64-v8a", "x86_64")) } } }\n'
build.write_text(s)
p=root/"AdvancedDownloadEditor.kt"
s=p.read_text()
def change(a,b):
    global s
    assert s.count(a)==1, f"Unexpected editor source: {a[:100]}"
    s=s.replace(a,b,1)
change('    val target=if(!batch&&validLinks)entries.first() else ""', '''    val target=if(!batch&&validLinks)entries.first() else ""
    val socialPlatform=SocialMediaRules104.platform(target)
    val containsSocial=entries.any{SocialMediaRules104.platform(it)!=null}
    var resolvedSocialUrl by rememberSaveable{mutableStateOf("")}
    val resolvedSocial=resolvedSocialUrl.isNotBlank()&&target==resolvedSocialUrl''')
change('        if(target.isNotBlank()){','        if(target.isNotBlank()&&socialPlatform==null){')
change('val valid=validLinks&&pageAllowed&&','val valid=validLinks&&!containsSocial&&(!resolvedSocial||delayText=="0")&&pageAllowed&&')
change('                }else if(checking){','''                }else if(socialPlatform!=null){
                    SocialMediaResolverCard104(target,socialPlatform){choice->
                        resolvedSocialUrl=choice.url
                        urls=choice.url
                        name=choice.filename
                        manualName=true
                        delayText="0"
                        message="Selected video. Start now; media links may expire."
                    }
                }else if(checking){''')
change('                    val m=metadata','''                    val m=metadata
                    if(resolvedSocial)Text("Social media video · selected quality",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)''')
change('if(validLinks&&pageAllowed&&!valid)Text("Check filename or advanced options.",','if(batch&&containsSocial)Text("Resolve social media links individually before adding them to the queue.",style=MaterialTheme.typography.bodySmall)\n                if(validLinks&&pageAllowed&&!valid&&!containsSocial)Text("Check filename or advanced options.",')
change('OutlinedButton(enabled=valid&&!checking,onClick={submit(true)}','OutlinedButton(enabled=valid&&!checking&&!resolvedSocial,onClick={submit(true)}')
p.write_text(s)
# Notices for experimental component. Full transitive AAR notices are a release gate.
assets=project/"src/main/assets"
assets.mkdir(parents=True,exist_ok=True)
shutil.copy2(base/"SocialMedia104-NOTICE.txt",assets/"social-media-104-notice.txt")
print("Applied experimental Social Media 1.0.4 overlay")
