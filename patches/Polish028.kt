package com.ddownloader.app
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

internal object PolishRules028 {
    fun stacked(width:Int,fontScale:Float)=width<380||fontScale>=1.25f
    fun contrast(a:Double,b:Double)=(maxOf(a,b)+0.05)/(minOf(a,b)+0.05)
    fun help(key:String)=when(key){
        "retries"->"Maximum attempts per failed HTTP segment."
        "retry_delay"->"Initial wait between retries; later attempts may wait longer."
        "connect"->"Time allowed to establish a connection."
        "read"->"Time allowed while waiting for incoming data."
        "default_task_limit"->"Maximum payload speed per new HTTP download."
        "metered_budget"->"Daily limit for metered HTTP payload, not your carrier bill."
        "connections"->"Parallel requests per new download; servers may support fewer."
        "schedule_start","schedule_stop"->"Local time. Equal start and stop hours permit the entire day."
        "schedule_battery"->"Minimum battery level for HTTP transfers, independent of the recurring window."
        "torrent_peers"->"Session peer limit; not a guaranteed number of connected peers."
        "storage_reserve"->"Keep this amount of storage available before starting supported transfers."
        else->""
    }
}
@Composable internal fun Contrast028(foreground:Color,background:Color):Color{
    val f=foreground.luminance().toDouble()
    val b=background.luminance().toDouble()
    if(PolishRules028.contrast(f,b)>=4.5)return foreground
    val target=if(PolishRules028.contrast(1.0,b)>PolishRules028.contrast(0.0,b))Color.White else Color.Black
    for(step in 1..20){
        val candidate=androidx.compose.ui.graphics.lerp(foreground,target,step/20f)
        if(PolishRules028.contrast(candidate.luminance().toDouble(),b)>=4.5)return candidate
    }
    return target
}
@Composable internal fun Feedback028(title:String,detail:String,error:Boolean=false,loading:Boolean=false){
    Surface(modifier=Modifier.fillMaxWidth().semantics{liveRegion=LiveRegionMode.Polite},shape=CardShape019(),color=if(error)MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant){
        Row(Modifier.padding(CardPadding019()),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            if(loading)CircularProgressIndicator(Modifier.size(24.dp),strokeWidth=2.dp)
            else Icon(if(error)Icons.Default.ErrorOutline else Icons.Default.Info,null,tint=if(error)MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f)){
                Text(title,style=MaterialTheme.typography.titleSmall,color=if(error)MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                if(detail.isNotBlank())Text(detail,style=MaterialTheme.typography.bodySmall,color=if(error)MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
@Composable internal fun Confirm028(title:String,detail:String,action:String,onDismiss:()->Unit,onConfirm:()->Unit,destructive:Boolean=false){
    AlertDialog(onDismissRequest=onDismiss,shape=RoundedCornerShape(20.dp),title={Text(title)},text={Text(detail)},confirmButton={TextButton(onClick=onConfirm,modifier=Modifier.heightIn(min=48.dp)){Text(action,color=if(destructive)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)}},dismissButton={TextButton(onClick=onDismiss,modifier=Modifier.heightIn(min=48.dp)){Text("Cancel")}})
}
