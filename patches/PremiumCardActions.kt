package com.ddownloader.app

import android.content.Intent
import android.content.ClipData
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.launch

@Composable internal fun CompletedActions(t:Transfer){
    val c=LocalContext.current
    var message by remember(t.id){mutableStateOf("")}
    val scope=rememberCoroutineScope()
    var busy by remember(t.id){mutableStateOf(false)}
    val mime=FileLibrary.mime(t.name)
    val picker=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument(mime)){uri->
        if(uri!=null){
            busy=true
            scope.launch {
                try{
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
                        val file=File(Transfers.directory(t.id),"completed.bin")
                        require(file.isFile){"File is missing"}
                        c.contentResolver.openOutputStream(uri,"w")?.use{out->file.inputStream().use{it.copyTo(out)}}?:error("Cannot write destination")
                    }
                    message="Saved successfully"
                }catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){message=e.message?:"Save failed"}finally{busy=false}
            }
        }
    }
    fun launch(share:Boolean){
        try{
            val f=File(Transfers.directory(t.id),"completed.bin")
            require(f.isFile){"File is missing"}
            val uri=FileLibrary.uri(c,f)
            val i=if(share)Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM,uri) else Intent(Intent.ACTION_VIEW).setDataAndType(uri,mime)
            i.clipData=ClipData.newRawUri(t.name,uri)
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            c.startActivity(Intent.createChooser(i,if(share)"Share "+t.name else "Open "+t.name))
        }catch(e:Exception){message=e.message?:"No compatible app found"}
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
        TextButton(onClick={launch(false)}){Icon(Icons.Default.OpenInNew,null,Modifier.size(17.dp));Spacer(Modifier.width(4.dp));Text("Open")}
        TextButton(onClick={launch(true)}){Icon(Icons.Default.Share,null,Modifier.size(17.dp));Spacer(Modifier.width(4.dp));Text("Share")}
        TextButton(enabled=!busy,onClick={picker.launch(t.name)}){Icon(Icons.Default.Folder,null,Modifier.size(17.dp));Spacer(Modifier.width(4.dp));Text("Save")}
    }
    if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
}
@Composable internal fun TransferDetails(t:Transfer){
    val c=LocalContext.current
    var open by remember(t.id){mutableStateOf(false)}
    IconButton(onClick={open=true}){Icon(Icons.Default.Info,"Download details")}
    if(open)AlertDialog(onDismissRequest={open=false},title={Text("Download details")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(t.name,style=MaterialTheme.typography.titleMedium)
            Text("Status: "+t.state)
            Text("Size: "+VisualRules.bytes(t.bytes)+" / "+VisualRules.bytes(t.total))
            Text("Priority: "+listOf("Low","Normal","High")[t.priority.coerceIn(0,2)])
            if(t.actualHash.isNotBlank()){
                Text("SHA-256: "+t.actualHash,style=MaterialTheme.typography.bodySmall)
                TextButton(onClick={val clipboard=c.getSystemService(android.content.ClipboardManager::class.java);clipboard.setPrimaryClip(ClipData.newPlainText("SHA-256",t.actualHash))}){Text("Copy checksum")}
            }
            if(t.error.isNotBlank())Text(t.error,color=MaterialTheme.colorScheme.error)
            if(t.exportError.isNotBlank())Text(t.exportError,color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={TextButton(onClick={open=false}){Text("Close")}})
}
