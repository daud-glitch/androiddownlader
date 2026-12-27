"""Phase 4: ordinary HTTP checkpoints, pacing, network handoff, and presets."""
from pathlib import Path
import shutil

root=next(Path("source").rglob("MainActivity.kt")).parent
project=next(Path("source").rglob("app/build.gradle.kts")).parent.parent

def edit(name,pairs):
    p=root/name
    s=p.read_text()
    for before,after in pairs:
        assert s.count(before)==1, f"{name}: baseline mismatch {before[:100]!r}"
        s=s.replace(before,after,1)
    p.write_text(s)

# Preserve the existing specialized media transfer code, replace ordinary HTTP only.
p=root/"HttpEngine.kt"
s=p.read_text()
anchor="    suspend fun download(t:Transfer)=coroutineScope {"
assert s.count(anchor)==1 and s.rstrip().endswith("}")
s=s[:s.index(anchor)]+Path("patches/http_download_phase4.txt").read_text()+"}\n"
p.write_text(s)

edit("DurableQueue.kt",[
    ('if(t.wifi||ExtraPrefs.bool(c,"unmetered_http",false))NetworkType.UNMETERED else NetworkType.CONNECTED',
     'if(ExtraPrefs.bool(c,"unmetered_http",false))NetworkType.UNMETERED else NetworkType.CONNECTED'),
    ('        return try{\n            setForeground(notification(t))',
     '        var foregroundReady=false\n        return try{\n            setForeground(notification(t))\n            foregroundReady=true'),
    ('val retry=!transferEligible(c,t)||(e is IllegalStateException && runAttemptCount<5)',
     'val legacyMedia=URL(t.url).path.endsWith(".m3u8",true);val retry=!transferEligible(c,t)||e is NetworkWaitPhase4||(runAttemptCount<5&&(HttpPlanPhase4.retryable(e)||(e is IllegalStateException&&(!foregroundReady||legacyMedia))))')
])
edit("AdvancedDownloadEditor.kt",[
    ('                Surface(onClick={advanced=!advanced}', '''                SettingChoice("Speed profile",HttpPlanPhase4.profileLabel(limit.toIntOrNull()?:0),HttpPlanPhase4.profiles.keys.toList()){choice->
                    HttpPlanPhase4.profiles[choice]?.let{limit=it.toString()}
                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){
                        Text("Wi-Fi only",style=MaterialTheme.typography.titleSmall)
                        Text(if(wifi)"Wait for Wi-Fi; no cellular fallback." else "Automatic network handoff may use mobile data.",style=MaterialTheme.typography.bodySmall)
                    }
                    Switch(wifi,{wifi=it})
                }
                Surface(onClick={advanced=!advanced}'''),
    ('                    Row(verticalAlignment=Alignment.CenterVertically){Text("Wi-Fi only",Modifier.weight(1f));Switch(wifi,{wifi=it})}\n',''),
])
edit("PremiumCardActions.kt",[
    ('            Text("Priority: "+listOf("Low","Normal","High")[t.priority.coerceIn(0,2)])',
     '''            Text("Priority: "+listOf("Low","Normal","High")[t.priority.coerceIn(0,2)])
            Text(if(t.wifi)"Network: Wi-Fi only" else "Network: allowed mobile data or Wi-Fi",style=MaterialTheme.typography.bodySmall)
            if(t.state in listOf("Active","Queued","Paused","Failed")&&!runCatching{java.net.URI(t.url).path.orEmpty().endsWith(".m3u8",true)}.getOrDefault(false)){
                SettingChoice("Speed profile",HttpPlanPhase4.profileLabel(t.limit),HttpPlanPhase4.profiles.keys.toList()){choice->
                    HttpPlanPhase4.profiles[choice]?.let{cap->Transfers.update(t.id){current->
                        if(current.state in listOf("Active","Queued","Paused","Failed"))current.copy(limit=cap)else current
                    }}
                }
            }''')
])
edit("Settings102.kt",[
    ('                ExtraNumber("Default per-file speed limit","default_task_limit",0,0,100000)',
     '''                val defaultCap=remember(revision){ExtraPrefs.int(c,"default_task_limit",0,0,100000)}
                SettingChoice("Default speed profile",HttpPlanPhase4.profileLabel(defaultCap),HttpPlanPhase4.profiles.keys.toList()){choice->
                    HttpPlanPhase4.profiles[choice]?.let{cap->ExtraPrefs.put(c,"default_task_limit",cap);SettingsUX027.changed(c,"Default speed profile")}
                }
                ExtraNumber("Custom per-file limit","default_task_limit",0,0,100000)''')
])
# The editor changes defaults only for the new transfer; active ordinary HTTP downloads read live task caps.
shutil.copyfile("patches/HttpPlanPhase4.kt",root/"HttpPlanPhase4.kt")
shutil.copyfile("tests/HttpPlanPhase4Test.kt",project/"app/src/test/java/com/ddownloader/app/HttpPlanPhase4Test.kt")
shutil.copyfile("tests/HttpRangeFixturePhase4Test.kt",project/"app/src/test/java/com/ddownloader/app/HttpRangeFixturePhase4Test.kt")
print("Phase 4 ordinary HTTP engine and quick controls applied. CI and device QA required.")
