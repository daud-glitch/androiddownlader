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
s,n=re.subn(r'\bdependencies\s*\{','dependencies {\n    implementation("dev.ffmpegkit-maintained:yt-dlp-android:2.0.2")\n    androidTestImplementation("androidx.test:runner:1.6.2")\n    androidTestImplementation("androidx.test.ext:junit:1.2.1")',s,count=1)
assert n==1
# This embedded Python engine has no 32-bit Android binaries.
assert 'android {' in s
s += '\nandroid { defaultConfig { ndk { abiFilters.clear(); abiFilters.addAll(listOf("arm64-v8a", "x86_64")) } } }\n'
s += '\nandroid { defaultConfig { testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner" } }\n'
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
    var resolvedAudioUrl by rememberSaveable{mutableStateOf("")}
    val resolvedSocial=resolvedSocialUrl.isNotBlank()&&target==resolvedSocialUrl''')
change('        if(target.isNotBlank()){','        if(target.isNotBlank()&&socialPlatform==null&&!resolvedSocial){')
change('val valid=validLinks&&pageAllowed&&canConfirm&&','val valid=validLinks&&!containsSocial&&(!resolvedSocial||delayText=="0")&&pageAllowed&&(resolvedSocial||canConfirm)&&')
change('if(valid)onSubmit(entries,','if(valid)onSubmit(if(resolvedSocial&&resolvedAudioUrl.isNotBlank())listOf(SocialMediaRules104.combine(target,resolvedAudioUrl)) else entries,')
change('                }else if(target.isNotBlank()&&!checkedCurrentLink){','''                }else if(socialPlatform!=null){
                    SocialMediaResolverCard104(target,socialPlatform){choice->
                        resolvedSocialUrl=choice.url
                        resolvedAudioUrl=choice.audioUrl
                        urls=choice.url
                        name=choice.filename
                        manualName=true
                        delayText="0"
                        message="Selected video. Start now; media links may expire."
                    }
                }else if(target.isNotBlank()&&!checkedCurrentLink&&!resolvedSocial){''')
change('                    val m=metadata','''                    val m=metadata
                    if(resolvedSocial)Text("Social media video · selected quality",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)''')
change('if(validLinks&&pageAllowed&&canConfirm&&!valid)Text("Check filename or advanced options.",','if(batch&&containsSocial)Text("Resolve social media links individually before adding them to the queue.",style=MaterialTheme.typography.bodySmall)\n                if(validLinks&&pageAllowed&&canConfirm&&!valid&&!containsSocial)Text("Check filename or advanced options.",')
change('OutlinedButton(enabled=valid&&!checking,onClick={submit(true)}','OutlinedButton(enabled=valid&&!checking&&!resolvedSocial,onClick={submit(true)}')
p.write_text(s)
# Notices for experimental component. Full transitive AAR notices are a release gate.
assets=project/"src/main/assets"
assets.mkdir(parents=True,exist_ok=True)
shutil.copy2(base/"SocialMedia104-NOTICE.txt",assets/"social-media-104-notice.txt")
print("Applied experimental Social Media 1.0.4 overlay")

# Same existing HTTP queue, networking restrictions, speed limiter and destination finalization.
engine=root/"HttpEngine.kt"
e=engine.read_text()
anchor='    suspend fun download(t:Transfer)=coroutineScope {'
assert e.count(anchor)==1
e=e.replace(anchor,Path("patches/SocialMuxEngine104.txt").read_text()+"\n"+anchor+"\n        SocialMediaRules104.split(t.url)?.let { pair -> downloadSocialPair(t,pair.first,pair.second); return@coroutineScope }",1)
engine.write_text(e)
shutil.copy2(base/"SocialMux104.kt",root/"SocialMux104.kt")
shutil.copy2(base/"NativeBrandSplashSocial104.kt",root/"NativeBrandSplash102.kt")
instrument=project/"src/androidTest/java/com/ddownloader/app/SocialMuxDevice104Test.kt"
instrument.parent.mkdir(parents=True,exist_ok=True)
shutil.copy2(base/"SocialMuxDevice104Test.kt",instrument)
