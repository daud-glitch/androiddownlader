package com.ddownloader.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ThumbnailUtils
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File

internal object LibraryRules021 {
    const val LARGE=100L*1024*1024
    fun large(bytes:Long)=bytes>=LARGE
    fun matches(name:String,bytes:Long,category:String,query:String)=
        name.contains(query,true)&&(category=="All"||category=="Large"&&large(bytes)||LibraryRules.category(name)==category)
}
internal object LibraryThumb021 {
    private val cache=object:LruCache<String,Bitmap>(4*1024*1024){
        override fun sizeOf(key:String,value:Bitmap)=value.allocationByteCount
    }
    private val gate=Semaphore(2)
    suspend fun get(f:File):Bitmap?=withContext(Dispatchers.IO){
        val key=f.path+":"+f.length()+":"+f.lastModified()
        cache.get(key)?.let{return@withContext it}
        gate.withPermit{
            cache.get(key)?.let{return@withPermit it}
            val bitmap=runCatching{
                when(LibraryRules.category(f.name)){
                    "Images"->{
                        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                        BitmapFactory.decodeFile(f.path,bounds)
                        var sample=1
                        while(maxOf(bounds.outWidth,bounds.outHeight)/sample>256)sample*=2
                        BitmapFactory.decodeFile(f.path,BitmapFactory.Options().apply{inSampleSize=sample;inPreferredConfig=Bitmap.Config.RGB_565})
                    }
                    "Video"->if(Build.VERSION.SDK_INT>=29)ThumbnailUtils.createVideoThumbnail(f,Size(192,108),null) else null
                    else->null
                }
            }.getOrNull()
            if(bitmap!=null)cache.put(key,bitmap)
            bitmap
        }
    }
}
@Composable internal fun LibraryThumbnail021(f:File,enabled:Boolean,size:Int=48){
    val bitmap by produceState<Bitmap?>(null,f.path,f.lastModified(),enabled){
        value=if(enabled)LibraryThumb021.get(f) else null
    }
    val image=bitmap
    if(image!=null)Image(image.asImageBitmap(),contentDescription="File thumbnail",modifier=Modifier.size(size.dp),contentScale=ContentScale.Crop)
    else FileTypeIcon(f.name)
}
@Composable internal fun LibraryDashboard021(files:List<File>,available:Long,total:Long,category:String,onCategory:(String)->Unit){
    Card(Modifier.fillMaxWidth(),shape=CardShape019(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)){
        Column(Modifier.padding(CardPadding019()),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text("File manager",style=MaterialTheme.typography.titleLarge)
            if(files.isEmpty()){
                Text("No files yet",style=MaterialTheme.typography.titleMedium)
                Text("Completed downloads appear here. Finish a transfer on the Queue tab, then open Files again.",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Text(VisualRules.bytes(available)+" available of "+VisualRules.bytes(total),style=MaterialTheme.typography.bodySmall)
                return@Column
            }
            Text(VisualRules.bytes(files.sumOf{it.length()})+" in library · "+files.size+" files",style=MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(progress={if(total>0)(1.0-available.toDouble()/total).toFloat().coerceIn(0f,1f) else 0f},modifier=Modifier.fillMaxWidth())
            Text(VisualRules.bytes(available)+" available of "+VisualRules.bytes(total),style=MaterialTheme.typography.bodySmall)
            val cats=listOf("Video","Audio","Images","Documents","Archives","Apps","Torrents","Other","Large")
            val icons=listOf(Icons.Default.Movie,Icons.Default.MusicNote,Icons.Default.Image,Icons.Default.Description,Icons.Default.FolderZip,Icons.Default.Apps,Icons.Default.Hub,Icons.Default.Folder,Icons.Default.Storage)
            cats.chunked(3).forEachIndexed{r,row->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    row.forEachIndexed{i,cat->
                        val count=files.count{LibraryRules021.matches(it.name,it.length(),cat,"")}
                        Surface(onClick={onCategory(if(category==cat)"All" else cat)},modifier=Modifier.weight(1f),shape=RoundedCornerShape(10.dp),color=if(category==cat)MaterialTheme.colorScheme.secondaryContainer else Color.Transparent){
                            Column(Modifier.padding(6.dp),horizontalAlignment=Alignment.CenterHorizontally){
                                ColorTile(icons[r*3+i],categoryColor(r*3+i+1),32)
                                Text(cat,maxLines=1,style=MaterialTheme.typography.labelSmall)
                                Text(count.toString(),style=MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable internal fun LibraryProperties021(f:File,onClose:()->Unit){
    var hash by remember(f.path){mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    val c=LocalContext.current
    AlertDialog(onDismissRequest=onClose,title={Text("File properties")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(f.name,style=MaterialTheme.typography.titleMedium)
            Text("Type: "+LibraryRules.category(f.name))
            Text("Size: "+VisualRules.bytes(f.length())+" ("+f.length()+" bytes)")
            Text("Modified: "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(f.lastModified())))
            Text("MIME: "+FileLibrary.mime(f.name))
            TextButton(enabled=!busy,onClick={busy=true;scope.launch{
                try{hash=withContext(Dispatchers.IO){f.inputStream().use{AdvancedRules.sha256(it)}}}
                catch(e:CancellationException){throw e}catch(e:Exception){hash="Unable to calculate checksum"}finally{busy=false}
            }}){Text("Calculate SHA-256")}
            if(busy)LinearProgressIndicator()
            if(hash.isNotBlank()){
                Text(hash,style=MaterialTheme.typography.bodySmall)
                TextButton(onClick={c.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("SHA-256",hash))}){Text("Copy checksum")}
            }
        }
    },confirmButton={TextButton(onClick=onClose){Text("Close")}})
}
