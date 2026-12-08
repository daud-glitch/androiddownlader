package com.ddownloader.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal fun settingsMatch(query:String,vararg terms:String):Boolean{
    val haystack=terms.joinToString(" ").lowercase().replace(Regex("[^\\p{L}\\p{N}]+")," ")
    return query.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter{it.isNotBlank()}.all{haystack.contains(it)}
}

@Composable internal fun SettingsCategory(index:Int,title:String,description:String,expanded:Boolean,onClick:()->Unit,content:@Composable ()->Unit){
    Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceContainer)){
        Surface(onClick=onClick,color=androidx.compose.ui.graphics.Color.Transparent,modifier=Modifier.fillMaxWidth()){
            Row(Modifier.padding(horizontal=12.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                SettingTileIcon(index)
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                    Text(title,style=MaterialTheme.typography.titleMedium)
                    Text(description,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(if(expanded)Icons.Default.ExpandLess else Icons.Default.ExpandMore,if(expanded)"Collapse "+title else "Expand "+title)
            }
        }
        if(expanded){
            HorizontalDivider(Modifier.padding(horizontal=12.dp),color=MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){content()}
        }
    }
}

@Composable internal fun SettingChoice(label:String,selected:String,options:List<String>,onSelect:(String)->Unit){
    var open by remember{mutableStateOf(false)}
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
        Box{
            OutlinedButton(onClick={open=true}){Text(selected);Icon(Icons.Default.ArrowDropDown,null)}
            DropdownMenu(expanded=open,onDismissRequest={open=false}){
                options.forEach{option->DropdownMenuItem(text={Text(option)},onClick={open=false;onSelect(option)},trailingIcon={if(option==selected)Icon(Icons.Default.Check,null)})}
            }
        }
    }
}
@Composable internal fun SettingsSlider(label:String,description:String,value:Int,min:Int,max:Int,onCommit:(Int)->Unit){
    var draft by remember(value){mutableIntStateOf(value.coerceIn(min,max))}
    Column(Modifier.fillMaxWidth()){
        Row(verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium);Text(draft.toString(),color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.titleMedium)}
        Text(description,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(value=draft.toFloat(),onValueChange={draft=it.roundToInt().coerceIn(min,max)},onValueChangeFinished={onCommit(draft)},valueRange=min.toFloat()..max.toFloat(),steps=0)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(min.toString(),style=MaterialTheme.typography.labelSmall);Text(max.toString(),style=MaterialTheme.typography.labelSmall)}
    }
}
