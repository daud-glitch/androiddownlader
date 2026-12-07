from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'AdvancedDownloadEditor.kt'
s=p.read_text()
s=s.replace('import java.net.URI','''import java.net.URI
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch''')
s=s.replace('    val batch=mode=="Batch"','''    val batch=mode=="Batch"
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var metadata by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }''')
s=s.replace('var charging by rememberSaveable(mode){mutableStateOf(false)}','var charging by rememberSaveable(mode){mutableStateOf(ExtraPrefs.bool(context,"default_charging",false))}')
s=s.replace('var limit by rememberSaveable(mode){mutableStateOf("0")}','var limit by rememberSaveable(mode){mutableStateOf(ExtraPrefs.int(context,"default_task_limit",0,0,100000).toString())}')
s=s.replace('    val entries=urls.lineSequence()', '''    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)scope.launch{
            runCatching{DownloadInspection.readLinks(context,uri)}.onSuccess{urls=it;metadata=if(it.isBlank())"No HTTP(S) links found" else "Links imported"}.onFailure{metadata="Unable to read link file"}
        }
    }
    val entries=urls.lineSequence()''')
s=s.replace('            if(batch)Text(entries.size.toString()', '''            if(batch)TextButton(onClick={picker.launch(arrayOf("text/plain"))}){Text("Import TXT links")}
            if(!batch)TextButton(enabled=!checking && entries.size==1 && valid,onClick={
                checking=true
                scope.launch{metadata=DownloadInspection.inspect(entries.first());checking=false}
            }){Text(if(checking)"Checking..." else "Check file size and type")}
            if(metadata.isNotBlank())Text(metadata,style=MaterialTheme.typography.bodySmall)
            if(batch)Text(entries.size.toString()''')
p.write_text(s)
p=root/'MainActivity.kt'
s=p.read_text().replace('connections concurrent queue retry timeout bandwidth','connections concurrent queue retry timeout bandwidth charging default task speed')
s=s.replace('ExtraNumber("Read timeout (seconds)","read",15,5,120)','''ExtraNumber("Read timeout (seconds)","read",15,5,120)
                ExtraNumber("Default individual speed limit (KiB/s)","default_task_limit",0,0,100000)
                ExtraToggle("Default charging-only downloads","default_charging",false)''')
s=s.replace('Text("Mobile data may incur charges when Wi-Fi only is off.")','''Text("Mobile data may incur charges when Wi-Fi only is off.")
                var network by remember { mutableStateOf("") }
                TextButton(onClick={network=DownloadInspection.network(c)}){Text("Check active network")}
                if(network.isNotBlank())Text(network)''')
s=s.replace('Version 1.0 (release candidate)','Version 0.9.8').replace('DDownloader 1.0 (release candidate)','DDownloader 0.9.8')
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'))
s=p.read_text().replace('versionCode = 19','versionCode = 20').replace('versionName = "0.9.7"','versionName = "0.9.8"')
p.write_text(s)
