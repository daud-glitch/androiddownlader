from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'AdvancedDownloadEditor.kt';s=p.read_text()
i=s.index('    ModalBottomSheet(')
s=s[:i]+'''    var renameOpen by remember{mutableStateOf(false)}
    var folderOpen by remember{mutableStateOf(false)}
    var draftName by remember{mutableStateOf("")}
    val shape=RoundedCornerShape(12.dp)
    fun pasteLink(){
        val clip=c.getSystemService(ClipboardManager::class.java).primaryClip
        val value=clip?.takeIf{it.itemCount>0}?.getItemAt(0)?.coerceToText(c)?.toString()
        if(!value.isNullOrBlank()&&value.length<=262144){urls=value;metadata=null;manualName=false;name="";message=""}
        else message="Clipboard has no usable link."
    }
    ModalBottomSheet(onDismissRequest=onDismiss,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),containerColor=MaterialTheme.colorScheme.surface){
        Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal=16.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text(if(batch)"Batch downloads" else "Add download",modifier=Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                IconButton(onClick=onDismiss){Icon(Icons.Default.Close,"Close")}
            }
            Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()).padding(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                OutlinedTextField(urls,{urls=it;metadata=null;manualName=false;name="";message=""},label={Text(if(batch)"Links (one per line)" else "Download link")},minLines=if(batch)3 else 1,maxLines=if(batch)6 else 2,modifier=Modifier.fillMaxWidth(),shape=shape,textStyle=MaterialTheme.typography.bodyMedium,trailingIcon={
                    Row{
                        IconButton(onClick={pasteLink()}){Icon(Icons.Default.ContentPaste,"Paste link")}
                        if(urls.isNotBlank())IconButton(onClick={urls="";metadata=null;manualName=false;name="";message=""}){Icon(Icons.Default.Close,"Clear link")}
                    }
                })
                if(batch){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text(entries.size.toString()+" links",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                        TextButton(onClick={importPicker.launch(arrayOf("text/plain"))}){Text("Import TXT")}
                    }
                }else if(checking){
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp)
                        Text("Checking link…",style=MaterialTheme.typography.bodySmall)
                    }
                }else{
                    val m=metadata
                    if(m?.page==true&&!pageAllowed){
                        Card(Modifier.fillMaxWidth(),shape=shape,colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondaryContainer)){
                            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                Text("Download page detected",style=MaterialTheme.typography.titleSmall)
                                Text("Open the page to select the file.",style=MaterialTheme.typography.bodySmall)
                                Button(onClick={onOpenPage(target)},modifier=Modifier.fillMaxWidth()){Text("Open in Browser")}
                                TextButton(onClick={name="webpage.html";manualName=true}){Text("Save webpage instead")}
                            }
                        }
                    }else{
                        Surface(onClick={draftName=name;renameOpen=true},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp),shape=shape,color=MaterialTheme.colorScheme.surfaceVariant){
                            Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                                FileTypeIcon(name.ifBlank{"download"})
                                Column(Modifier.weight(1f)){
                                    Text(name.ifBlank{"Automatic filename"},style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    Text(if(m!=null&&m.error.isBlank())listOfNotNull(if(m.size>=0)VisualRules.bytes(m.size) else null,m.mime.takeIf{it.isNotBlank()}).joinToString(" · ").ifBlank{"Unknown size"} else "Tap to rename",style=MaterialTheme.typography.bodySmall)
                                }
                                Icon(Icons.Default.Edit,"Rename file",modifier=Modifier.size(20.dp))
                            }
                        }
                        if(m?.error?.isNotBlank()==true)Row(verticalAlignment=Alignment.CenterVertically){
                            Text(m.error,modifier=Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                            TextButton(onClick={refresh++}){Text("Retry check")}
                        }
                    }
                }
                Surface(onClick={folderOpen=true},modifier=Modifier.fillMaxWidth().heightIn(min=56.dp),shape=shape,color=MaterialTheme.colorScheme.surfaceVariant){
                    Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        Icon(Icons.Default.Folder,"",tint=MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)){
                            Text("Save to",style=MaterialTheme.typography.titleSmall)
                            Text(if(destination.isBlank())"App storage" else runCatching{DocumentsContract.getTreeDocumentId(Uri.parse(destination))}.getOrDefault("Selected folder"),style=MaterialTheme.typography.bodySmall,maxLines=2)
                        }
                        Icon(Icons.Default.ChevronRight,"Change folder")
                    }
                }
                Surface(onClick={advanced=!advanced},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=shape,color=MaterialTheme.colorScheme.surfaceVariant){
                    Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        Icon(Icons.Default.Settings,null,tint=MaterialTheme.colorScheme.primary)
                        Text("Advanced options",Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
                        Icon(if(advanced)Icons.Default.ExpandLess else Icons.Default.ExpandMore,if(advanced)"Collapse" else "Expand")
                    }
                }
                if(advanced){
                    PresetNumber026("Connections","connections",connections,defaults.connections,1,32){connections=it}
                    SettingChoice("Priority",listOf("Low","Normal","High")[priority],listOf("Low","Normal","High")){priority=listOf("Low","Normal","High").indexOf(it).coerceIn(0,2)}
                    Row(verticalAlignment=Alignment.CenterVertically){Text("Wi-Fi only",Modifier.weight(1f));Switch(wifi,{wifi=it})}
                    Row(verticalAlignment=Alignment.CenterVertically){Text("Charging only",Modifier.weight(1f));Switch(charging,{charging=it})}
                    PresetNumber026("Start delay","delay",delayText.toIntOrNull()?:0,0,0,10080){delayText=it.toString()}
                    PresetNumber026("Speed limit","default_task_limit",limit.toIntOrNull()?:0,0,0,100000){limit=it.toString()}
                    if(!batch)OutlinedTextField(hash,{hash=it},label={Text("Expected SHA-256 (optional)")},modifier=Modifier.fillMaxWidth(),isError=hash.isNotBlank()&&!hash.trim().matches(Regex("[a-fA-F0-9]{64}")))
                }
                if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
                if(urls.isNotBlank()&&!validLinks)Text("Enter valid HTTP(S) links.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                if(validLinks&&pageAllowed&&!valid)Text("Check filename or advanced options.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().padding(vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedButton(enabled=valid&&!checking,onClick={submit(true)},modifier=Modifier.weight(1f).heightIn(min=48.dp),shape=shape){Text("Later")}
                Button(enabled=valid&&!checking,onClick={submit(false)},modifier=Modifier.weight(2f).heightIn(min=48.dp),shape=shape){Icon(Icons.Default.Download,null,modifier=Modifier.size(18.dp));Spacer(Modifier.width(6.dp));Text(if(delayText.toLongOrNull()?.let{it>0}==true)"Schedule" else "Download")}
            }
        }
    }
    if(renameOpen)AlertDialog(onDismissRequest={renameOpen=false},title={Text("Filename")},text={OutlinedTextField(draftName,{draftName=it},singleLine=true,label={Text("Name and extension")},isError=!SheetRules.validName(draftName),supportingText={Text("Leave empty for automatic naming.")})},confirmButton={TextButton(enabled=SheetRules.validName(draftName),onClick={name=draftName;manualName=draftName.isNotBlank();renameOpen=false}){Text("Apply")}},dismissButton={TextButton(onClick={renameOpen=false}){Text("Cancel")}})
    if(folderOpen)AlertDialog(onDismissRequest={folderOpen=false},title={Text("Save to")},text={Column{
        TextButton(onClick={destination="";folderOpen=false}){Text("App storage")}
        TextButton(onClick={folderOpen=false;folderPicker.launch(null)}){Text("Choose folder")}
    }},confirmButton={TextButton(onClick={folderOpen=false}){Text("Close")}})
}
'''
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 54' in s;p.write_text(s.replace('versionCode = 54','versionCode = 55').replace('versionName = "0.9.29.1"','versionName = "0.9.29.2"'))
