from pathlib import Path
root=next(Path('source').rglob('Browser.kt')).parent
p=root/'Browser.kt';s=p.read_text()
a='    var siteOptions by remember(tab.id)'
assert a in s
s=s.replace(a,'''    var smartOpen by remember(tab.id,tab.url){mutableStateOf(false)}
    var smartBusy by remember(tab.id,tab.url){mutableStateOf(false)}
    var smartResults by remember(tab.id,tab.url){mutableStateOf<List<String>>(emptyList())}
'''+a,1)
a='                DropdownMenuItem(text={Text("Site text size")}'
assert a in s
s=s.replace(a,'''                DropdownMenuItem(text={Text("Find downloadable files")},onClick={
                    menu=false;smartOpen=true;smartBusy=true;smartResults=emptyList()
                    val view=tab.view
                    if(view==null){smartBusy=false}else{SmartLinks.scan(view){links->smartResults=links;smartBusy=false}}
                }),
'''+a,1)
a='    if(siteOptions){'
assert a in s
s=s.replace(a,'''    if(smartOpen) { AlertDialog(onDismissRequest={smartOpen=false},title={Text("Smart link detection")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Public file links on the current page. Select a file you have permission to save.",style=MaterialTheme.typography.bodySmall)
            if(smartBusy)LinearProgressIndicator(Modifier.fillMaxWidth())
            else if(smartResults.isEmpty())Text("No supported file links found. Use the website's normal download button if available.")
            else LazyColumn(Modifier.heightIn(max=360.dp)){
                items(smartResults){url->
                    TextButton(onClick={smartOpen=false;state.pendingDownload=url}){
                        Column(Modifier.fillMaxWidth()){
                            Text(Uri.parse(url).lastPathSegment.orEmpty(),maxLines=2)
                            Text(Uri.parse(url).host.orEmpty(),style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    },confirmButton={TextButton(onClick={smartOpen=false}){Text("Close")}}) }
'''+a,1)
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 34' in s;p.write_text(s.replace('versionCode = 34','versionCode = 35').replace('versionName = "0.9.15.1"','versionName = "0.9.15.2"'))
