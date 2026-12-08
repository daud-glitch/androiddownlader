from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt';s=p.read_text()
i=s.index('@Composable private fun DownloadsScreen(');j=s.index('@Composable private fun SettingsScreen(',i)
part=s[i:j]
a='    val rows=remember(filtered,columns){filtered.chunked(columns)}'
assert a in part
part=part.replace(a,a+'''
    var selectedIds by remember(selected,query){mutableStateOf(emptySet<String>())}
    androidx.activity.compose.BackHandler(enabled=selectedIds.isNotEmpty()){selectedIds=emptySet()}
''',1)
a='DashboardLayoutControls(mode,graph,{DashboardPrefs.setMode(c,it)},{DashboardPrefs.setGraph(c,it)})'
assert a in part
part=part.replace(a,a+'\n                if(selected!=6)BulkTransferBar022(tasks,filtered,selectedIds,{selectedIds=it})',1)
a='AdaptiveTransferTile(t,mode){TransferCard(t)}'
assert a in part
part=part.replace(a,'TransferSelection022(t,t.id in selectedIds,{selectedIds=if(t.id in selectedIds)selectedIds-t.id else selectedIds+t.id}){AdaptiveTransferTile(t,mode){TransferCard(t)}}',1)
s=s[:i]+part+s[j:]
a='key(UiPrefs.version.collectAsState().value){UiOptionsPanel()}'
assert a in s
s=s.replace(a,a+'\n                GestureSettings022()',1)
p.write_text(s)
p=root/'FileLibrary.kt';s=p.read_text()
a='        TextButton(onClick={bulk=visible.map{it.name}.toSet()-bulk},enabled=!busy)'
assert a in s
s=s.replace(a,'        TextButton(onClick={bulk=BulkRules022.invert(bulk,visible.map{it.name}.toSet())},enabled=!busy)',1)
a='        Row{TextButton(onClick={bulkDestinationNames=bulk;bulkMove=false;bulkExport.launch(null)}'
assert a in s
s=s.replace(a,'''        if(bulk.isNotEmpty()){
            Text(bulk.size.toString()+" selected library files",style=MaterialTheme.typography.titleSmall)
            TextButton(enabled=!busy,onClick={runCatching{shareLibrary022(c,files.filter{it.name in bulk})}.onFailure{message=it.message?:"Sharing failed"}}){Text("Share selected")}
        }
'''+a,1)
# Attach gestures to thumbnail regions only, leaving existing buttons and scroll behavior intact.
a='LibraryThumbnail021(f,thumbnails,72);Text(f.name,maxLines=2)'
assert a in s
s=s.replace(a,'GestureRegion022(!busy,{bulk=if(f.name in bulk)bulk-f.name else bulk+f.name},{properties=f}){LibraryThumbnail021(f,thumbnails,72)};Text(f.name,maxLines=2)',1)
a='LibraryThumbnail021(f,thumbnails);Column(Modifier.weight(1f).padding(8.dp))'
assert a in s
s=s.replace(a,'Box(Modifier.width(48.dp)){GestureRegion022(!busy,{bulk=if(f.name in bulk)bulk-f.name else bulk+f.name},{menu=true}){LibraryThumbnail021(f,thumbnails)}};Column(Modifier.weight(1f).padding(8.dp))',1)
# Require an explicit confirmation before moving selected library copies.
a='var bulkMove by remember{mutableStateOf(false)}'
assert a in s
s=s.replace(a,'var confirmMove022 by remember{mutableStateOf(false)};'+a,1)
a='bulkDestinationNames=bulk;bulkMove=true;bulkExport.launch(null)'
assert a in s
s=s.replace(a,'confirmMove022=true',1)
a='        if(confirmBulk)AlertDialog'
assert a in s
s=s.replace(a,'''        if(confirmMove022)AlertDialog(onDismissRequest={confirmMove022=false},title={Text("Move selected library files?")},text={Text("Choose a destination. Source library copies are removed only after their destination checksum is verified. Original transfers remain intact.")},confirmButton={TextButton(onClick={confirmMove022=false;bulkDestinationNames=bulk;bulkMove=true;bulkExport.launch(null)}){Text("Choose folder")}},dismissButton={TextButton(onClick={confirmMove022=false}){Text("Cancel")}})
'''+a,1)
p.write_text(s)
p=root/'SettingsArchive.kt';s=p.read_text().replace('private val boolKeys=("','private val boolKeys=("gesture_swipe gesture_hold gesture_haptic ',1)
s=s.replace('ui_fab ui_animation",','ui_fab ui_animation gesture_swipe gesture_hold gesture_haptic",',1)
p.write_text(s)
p=root/'AdvancedStyle019.kt';s=p.read_text().replace('"ui_fab","ui_animation")','"ui_fab","ui_animation","gesture_swipe","gesture_hold","gesture_haptic")',1);p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 45' in s;p.write_text(s.replace('versionCode = 45','versionCode = 46').replace('versionName = "0.9.21"','versionName = "0.9.22"'))
test=p.parent/'src/test/java/com/ddownloader/app/Bulk022Test.kt'
test.write_text('''package com.ddownloader.app
import org.junit.Test
import org.junit.Assert.*
class Bulk022Test{
 @Test fun safeActions(){
    assertTrue(BulkRules022.eligible("Active","pause"))
    assertTrue(BulkRules022.eligible("Failed","retry"))
    assertFalse(BulkRules022.eligible("Completed","cancel"))
    assertFalse(BulkRules022.eligible("Active","retry"))
    assertFalse(BulkRules022.eligible("Completed","priority"))
 }
 @Test fun invert(){assertEquals(setOf("hidden","b"),BulkRules022.invert(setOf("hidden","a"),setOf("a","b")))}
}
''')
