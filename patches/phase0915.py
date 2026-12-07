from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
def edit(file,pairs):
 p=root/file;s=p.read_text()
 for a,b in pairs:
  assert a in s,(file,a[:150])
  s=s.replace(a,b,1)
 p.write_text(s)
edit('MainActivity.kt',[
 ('else if(page==Page.Downloads || page==Page.Home) Column { Text("DDownloader"); Text("by Muhammad Daud",style=MaterialTheme.typography.labelSmall) } else Text(page.title)','''else if(page==Page.Downloads || page==Page.Home) Column { Text("DDownloader",style=MaterialTheme.typography.titleMedium,maxLines=1,softWrap=false,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis); Text("by Muhammad Daud",style=MaterialTheme.typography.labelSmall,maxLines=1,softWrap=false) } else Text(page.title,style=MaterialTheme.typography.titleMedium,maxLines=1)'''),
 ('Text("HTTP speed: "+VisualRules.bytes(tasks.filter{it.state=="Active"}.sumOf{it.speed})+"/s",style=MaterialTheme.typography.titleMedium)\n    Text(tasks.count{it.state=="Active"}.toString()+" active / "+tasks.count{it.state=="Queued"}+" queued / "+tasks.count{it.state=="Completed"}+" completed",style=MaterialTheme.typography.bodySmall)','CompactTransferSummary(tasks)'),
 ('Text(icons[index],color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.headlineSmall)','SettingTileIcon(index)'),
 ('Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp))','Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp))'),
 ('if(section==name || search.isNotBlank()) when(name){','if(section==name && search.isBlank()) when(name){'),
 ('style=MaterialTheme.typography.headlineSmall);Text("by Muhammad Daud"','style=MaterialTheme.typography.titleLarge);Text("by Muhammad Daud"'),
])
edit('AppearanceOptions.kt',[
 ('val compact:Boolean=false','val compact:Boolean=true'),
 ('p.getBoolean("compact",false)','p.getBoolean("compact",true)'),
 ('base.copy(primary=accent,onPrimary=if(accent.luminance()>0.179f)Color.Black else Color.White)','base.copy(primary=accent,onPrimary=if(accent.luminance()>0.179f)Color.Black else Color.White,primaryContainer=if(isDark)Color(0xFF17365D) else Color(0xFFDCEBFF),onPrimaryContainer=if(isDark)Color(0xFFD6E8FF) else Color(0xFF103A70),secondaryContainer=if(isDark)Color(0xFF203653) else Color(0xFFE2EDFA),onSecondaryContainer=if(isDark)Color(0xFFE2EEFF) else Color(0xFF15365B),surfaceVariant=if(isDark)Color(0xFF17263B) else Color(0xFFEDF3FA),surfaceContainerHigh=if(isDark)Color(0xFF17263B) else Color(0xFFEDF3FA),surfaceContainer=if(isDark)Color(0xFF142239) else Color(0xFFF0F5FC))'),
])
edit('PremiumVisuals.kt',[
 ('ExtraPrefs.bool(androidx.compose.ui.platform.LocalContext.current,"ui_animation",true)','ExtraPrefs.bool(androidx.compose.ui.platform.LocalContext.current,"ui_animation",false)'),
 ('Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer),contentAlignment=Alignment.Center){Icon(icon,null,tint=MaterialTheme.colorScheme.onPrimaryContainer)}','ColorTile(icon,when(LibraryRules.category(name)){"Video"->Color(0xFF2563EB);"Audio"->Color(0xFFDB2777);"Images"->Color(0xFF0D9488);"Documents"->Color(0xFF7C3AED);"Archives"->Color(0xFFB45309);"Apps"->Color(0xFF059669);else->Color(0xFF475569)})'),
])
p=root/'ExtraPrefs.kt';s=p.read_text()
i=s.index('@Composable internal fun ExtraNumber')
j=s.index('@Composable internal fun ExtraToggle',i)
s=s[:i]+'''@Composable internal fun ExtraNumber(label:String,k:String,d:Int,min:Int,max:Int){
    val c=LocalContext.current
    var value by remember(k){mutableIntStateOf(ExtraPrefs.int(c,k,d,min,max))}
    var open by remember(k){mutableStateOf(false)}
    var draft by remember(k){mutableStateOf("")}
    val display=if(k=="default_priority")listOf("Low","Normal","High")[value.coerceIn(0,2)] else if(value==0 && label.contains("unlimited",true))"Unlimited" else value.toString()
    OutlinedCard(onClick={draft=value.toString();open=true},modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(12.dp)){
        Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
            Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.width(8.dp));Text(display+"  ›",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelLarge)
        }
    }
    if(open)AlertDialog(onDismissRequest={open=false},title={Text(label)},text={
        if(k=="default_priority")Column{listOf("Low","Normal","High").forEachIndexed{i,n->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(draft==i.toString(),{draft=i.toString()});Text(n)}}}
        else OutlinedTextField(draft,{draft=it},singleLine=true,label={Text("Value ($min–$max)")},keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Number))
    },confirmButton={TextButton(enabled=draft.toIntOrNull()?.let{it in min..max}==true,onClick={value=draft.toInt();ExtraPrefs.put(c,k,value);open=false}){Text("Apply")}},dismissButton={TextButton(onClick={open=false}){Text("Cancel")}})
}
'''+s[j:]
p.write_text(s)
# Reject unexpected HTML responses rather than silently saving a landing/login page.
edit('HttpEngine.kt',[
 ('code=probe.responseCode; require(code==200 || code==206){"HTTP $code"}','code=probe.responseCode; require(code==200 || code==206){"HTTP $code"}\n            validateDownloadResponse(probe,t.name)'),
 ('val status=c.responseCode\n                        require(if(segmented)','val status=c.responseCode\n                        validateDownloadResponse(c,t.name)\n                        require(if(segmented)'),
 ('    private fun connection(t:Transfer,','''    private fun validateDownloadResponse(c:HttpURLConnection,name:String){
        val mime=c.contentType.orEmpty().substringBefore(';').trim().lowercase()
        require(mime !in listOf("text/html","application/xhtml+xml") || name.endsWith(".html",true)||name.endsWith(".htm",true)){"This link returned a web page, not a file. Open it in Browser and choose the actual download link."}
    }
    private fun connection(t:Transfer,'''),
])
p=root/'DownloadInspection.kt';s=p.read_text().replace('c.instanceFollowRedirects=false','c.instanceFollowRedirects=true').replace('val type=c.contentType ?: "Unknown type"','val type=c.contentType ?: "Unknown type"\n                    if(type.substringBefore(";").trim().lowercase() in listOf("text/html","application/xhtml+xml")) return@runCatching "Web page detected. Open it in Browser and select the actual file link."')
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 32' in s;s=s.replace('versionCode = 32','versionCode = 33').replace('versionName = "0.9.14"','versionName = "0.9.15"');p.write_text(s)
