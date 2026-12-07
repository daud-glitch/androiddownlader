from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt';s=p.read_text()
def edit(a,b):
 global s
 assert a in s,a
 s=s.replace(a,b,1)
edit('else Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),','else Box(Modifier.fillMaxSize().padding(padding),contentAlignment=Alignment.TopCenter){ Column(Modifier.widthIn(max=900.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),')
# Close the additional Box immediately after the page Column.
i=s.index('else Box(Modifier.fillMaxSize().padding(padding)')
j=s.index('        addMode?.let',i)
segment=s[i:j]
needle='\n            }\n        }'
assert needle in segment
segment=segment.replace(needle,'\n            }}\n        }',1)
s=s[:i]+segment+s[j:]
edit('else filtered.forEach { TransferCard(it) }','''else if(androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp>=840){
        filtered.chunked(2).forEach{pair->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
            pair.forEach{t->Box(Modifier.weight(1f)){key(t.id){TransferCard(t)}}}
            if(pair.size==1)Spacer(Modifier.weight(1f))
        }}
    }else filtered.forEach { key(it.id){TransferCard(it)} }''')
# Ensure downloads remain reachable even when drawer filters are hidden.
edit('listOf(Page.Browser,Page.Files,Page.Settings,Page.Home).forEach','listOf(Page.Downloads,Page.Browser,Page.Files,Page.Settings,Page.Home).forEach')
p.write_text(s)
app=next(Path('source').rglob('app/build.gradle.kts')).parent
# CI emulator uses x86_64; native ARM artifacts remain unchanged for normal builds.
p=app/'build.gradle.kts';s=p.read_text()
s=s.replace('versionCode = 30','versionCode = 31').replace('versionName = "0.9.13"','versionName = "0.9.13.1"')
assert 'applicationId = "tech.ddowloader.www"' in s
p.write_text(s)
