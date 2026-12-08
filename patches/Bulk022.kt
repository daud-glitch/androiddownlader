package com.ddownloader.app

import android.content.Context
import android.content.Intent
import android.content.ClipData
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.io.File

internal object BulkRules022{
    fun eligible(state:String,action:String)=when(action){
        "pause"->state in listOf("Active","Queued")
        "resume"->state in listOf("Paused","Failed","Cancelled")
        "retry"->state=="Failed"
        "cancel"->state in listOf("Active","Queued","Paused","Failed")
        "priority"->state in listOf("Active","Queued","Paused","Failed")
        else->false
    }
    fun invert(selected:Set<String>,visible:Set<String>)=(selected-visible)+(visible-selected)
}
@Composable internal fun GestureRegion022(enabled:Boolean,onHold:()->Unit,onSwipe:(Boolean)->Unit,content:@Composable ()->Unit){
    val c=LocalContext.current
    val haptic=LocalHapticFeedback.current
    val hold by rememberUpdatedState(onHold)
    val swipe by rememberUpdatedState(onSwipe)
    val prefs by UiPrefs.version.collectAsState()
    val longPress=remember(prefs){ExtraPrefs.bool(c,"gesture_hold",true)}
    val horizontal=remember(prefs){ExtraPrefs.bool(c,"gesture_swipe",true)}
    val feedback=remember(prefs){ExtraPrefs.bool(c,"gesture_haptic",false)}
    var modifier=Modifier.fillMaxWidth()
    if(enabled&&longPress)modifier=modifier.pointerInput(feedback){
        detectTapGestures(onLongPress={if(feedback)haptic.performHapticFeedback(HapticFeedbackType.LongPress);hold()})
    }
    if(enabled&&horizontal)modifier=modifier.pointerInput(feedback){
        var distance=0f
        detectHorizontalDragGestures(onDragStart={distance=0f},onDragCancel={distance=0f},onDragEnd={
            if(kotlin.math.abs(distance)>=72.dp.toPx()){
                if(feedback)haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                swipe(distance>0)
            }
            distance=0f
        }){change,amount->change.consume();distance+=amount}
    }
    Box(modifier){content()}
}
@Composable internal fun BulkTransferBar022(tasks:List<Transfer>,visible:List<Transfer>,selected:Set<String>,onChange:(Set<String>)->Unit){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    val targets=tasks.filter{it.id in selected}
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var confirm by remember{mutableStateOf<List<String>?>(null)}
    var menu by remember{mutableStateOf(false)}
    fun perform(ids:List<String>,action:String,priority:Int=1){
        if(busy)return
        busy=true
        scope.launch{
            try{
                val result=withContext(Dispatchers.IO){
                    var done=0;var failed=0
                    ids.distinct().forEach{id->
                        ensureActive()
                        val t=Transfers.tasks.value.firstOrNull{it.id==id}
                        if(t!=null&&BulkRules022.eligible(t.state,action)){
                            try{
                                if(action=="priority")Transfers.update(id){current->if(BulkRules022.eligible(current.state,action))current.copy(priority=priority)else current}
                                else Transfers.start(c,if(action=="retry")"resume" else action,id)
                                done++
                            }catch(e:CancellationException){throw e}catch(e:Exception){failed++}
                        }
                    }
                    "$done updated · $failed failed"
                }
                message=result
            }finally{busy=false}
        }
    }
    Card(Modifier.fillMaxWidth(),shape=CardShape019()){
        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Text(if(selected.isEmpty())"Select downloads" else targets.size.toString()+" selected",Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
                TextButton(enabled=!busy,onClick={onChange(visible.map{it.id}.toSet())}){Text("All")}
                TextButton(enabled=!busy,onClick={onChange(BulkRules022.invert(selected,visible.map{it.id}.toSet()))}){Text("Invert")}
                IconButton(enabled=!busy,onClick={onChange(emptySet())}){Icon(Icons.Default.Close,"Clear selection")}
            }
            if(targets.isNotEmpty()){
                Row(verticalAlignment=Alignment.CenterVertically){
                    IconButton(enabled=!busy&&targets.any{BulkRules022.eligible(it.state,"pause")},onClick={perform(targets.map{it.id},"pause")}){Icon(Icons.Default.Pause,"Pause selected")}
                    IconButton(enabled=!busy&&targets.any{BulkRules022.eligible(it.state,"resume")},onClick={perform(targets.map{it.id},"resume")}){Icon(Icons.Default.PlayArrow,"Resume selected")}
                    IconButton(enabled=!busy&&targets.any{it.state=="Failed"},onClick={perform(targets.map{it.id},"retry")}){Icon(Icons.Default.Refresh,"Retry failed selected")}
                    IconButton(enabled=!busy&&targets.any{BulkRules022.eligible(it.state,"cancel")},onClick={confirm=targets.filter{BulkRules022.eligible(it.state,"cancel")}.map{it.id}}){Icon(Icons.Default.Stop,"Cancel selected")}
                    Box{
                        IconButton(enabled=!busy,onClick={menu=true}){Icon(Icons.Default.MoreVert,"Batch priority")}
                        DropdownMenu(expanded=menu,onDismissRequest={menu=false}){
                            listOf("Low","Normal","High").forEachIndexed{i,label->DropdownMenuItem(text={Text(label+" priority")},onClick={menu=false;perform(targets.map{it.id},"priority",i)})}
                        }
                    }
                }
            }
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
        }
    }
    confirm?.let{ids->AlertDialog(onDismissRequest={confirm=null},title={Text("Cancel selected downloads?")},text={Text("Cancel "+ids.size+" eligible transfers. Completed files are excluded.")},confirmButton={TextButton(onClick={confirm=null;perform(ids,"cancel")}){Text("Cancel downloads")}},dismissButton={TextButton(onClick={confirm=null}){Text("Keep downloads")}})}
}
@Composable internal fun TransferSelection022(t:Transfer,selected:Boolean,onSelect:()->Unit,content:@Composable ()->Unit){
    val c=LocalContext.current
    var actions by remember(t.id){mutableStateOf(false)}
    Column{
        GestureRegion022(true,onSelect,{right->
            if(right){
                if(BulkRules022.eligible(t.state,"pause"))Transfers.start(c,"pause",t.id)
                else if(BulkRules022.eligible(t.state,"resume"))Transfers.start(c,"resume",t.id)
                else actions=!actions
            }else actions=!actions
        }){
            Column{
                Row(verticalAlignment=Alignment.CenterVertically){
                    Checkbox(selected,{onSelect()})
                    Text("Select",style=MaterialTheme.typography.labelSmall,modifier=Modifier.weight(1f))
                    IconButton(onClick={actions=!actions}){Icon(Icons.Default.MoreHoriz,"Show transfer shortcuts")}
                }
                content()
            }
        }
        if(actions){
            Row{
                TextButton(enabled=BulkRules022.eligible(t.state,"pause"),onClick={Transfers.start(c,"pause",t.id)}){Text("Pause")}
                TextButton(enabled=BulkRules022.eligible(t.state,"resume"),onClick={Transfers.start(c,"resume",t.id)}){Text("Resume")}
                TransferDetails(t)
            }
        }
    }
}
internal fun shareLibrary022(c:Context,files:List<File>){
    require(files.isNotEmpty()){"Select files first"}
    require(files.size<=100){"Share at most 100 files at a time"}
    val uris=ArrayList(files.map{FileLibrary.uri(c,it)})
    val types=files.map{FileLibrary.mime(it.name)}.distinct()
    val intent=Intent(Intent.ACTION_SEND_MULTIPLE).setType(types.singleOrNull()?:"*/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris)
    intent.clipData=ClipData.newRawUri(files.first().name,uris.first()).apply{uris.drop(1).forEach{addItem(ClipData.Item(it))}}
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    c.startActivity(Intent.createChooser(intent,"Share selected files"))
}
@Composable internal fun GestureSettings022(){
    val c=LocalContext.current
    val version by UiPrefs.version.collectAsState()
    Text("Gestures and selection",style=MaterialTheme.typography.titleMedium)
    listOf(Triple("Swipe shortcuts","gesture_swipe",true),Triple("Long-press selection","gesture_hold",true),Triple("Haptic feedback","gesture_haptic",false)).forEach{(label,key,default)->
        Row(verticalAlignment=Alignment.CenterVertically){
            Text(label,Modifier.weight(1f))
            Switch(remember(version){ExtraPrefs.bool(c,key,default)},{ExtraPrefs.put(c,key,it);UiPrefs.version.value++})
        }
    }
    Text("Swipe right to pause or resume a transfer. Swipe left for shortcuts. Long-press selects a file or transfer. Buttons remain available.",style=MaterialTheme.typography.bodySmall)
}
