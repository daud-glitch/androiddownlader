from pathlib import Path
import shutil
root = next(Path("source").rglob("MainActivity.kt")).parent
base = Path("patches")
def edit(name, changes):
    path = root / name
    s = path.read_text()
    for old, new in changes:
        assert s.count(old) == 1, (name, old[:120], s.count(old))
        s = s.replace(old, new, 1)
    path.write_text(s)

edit("MainActivity.kt", [
    ('settingsParent=if(settingsSection=="advanced")"advanced" else "";settingsSection=id',
     'settingsParent=UiRulesPhase5.parent(settingsSection);settingsSection=id'),
    ('var selecting by remember{mutableStateOf(false)}\n    val labels=listOf("All","Active","Paused","Queued","Completed","Failed","Torrents","Scheduler")',
     'var selecting by remember(selected,query,fileType){mutableStateOf(false)}\n    val labels=listOf("All","Active","Paused","Queued","Completed","Failed","Torrents","Scheduler")'),
    ('    androidx.activity.compose.BackHandler(enabled=selection.isNotEmpty()||selecting)',
     '    val visibleIds=filtered.map{it.id}.toSet()\n    LaunchedEffect(visibleIds){selection=UiRulesPhase5.visibleSelection(selection,visibleIds)}\n    androidx.activity.compose.BackHandler(enabled=selection.isNotEmpty()||selecting)'),
    ('listOf(0,1,4).forEach{i->FilterChip(selected=selected==i,onClick={onSelect(i)},label={Text(labels[i])})}',
     'UiRulesPhase5.primaryStatuses.forEach{i->FilterChip(selected=selected==i,onClick={onSelect(i)},label={Text(labels[i])})}'),
    ('selected !in listOf(0,1,4)', 'selected !in UiRulesPhase5.primaryStatuses'),
    ('selected in listOf(0,1,4)', 'selected in UiRulesPhase5.primaryStatuses'),
    ('listOf(2,3,5,6,7).forEach', 'UiRulesPhase5.otherStatuses.forEach'),
    ('if(selected!=6&&(selecting||selection.isNotEmpty()))BulkTransferBar022(tasks,filtered,selection,{selection=it})',
     'if(selected!=6&&(selecting||selection.isNotEmpty()))BulkTransferBar022(tasks,filtered,UiRulesPhase5.visibleSelection(selection,visibleIds),{selection=UiRulesPhase5.visibleSelection(it,visibleIds)})'),
    ('if(selected!=6)item{DownloadOverview102(tasks)}', 'if(selected==0&&query.isBlank()&&fileType=="Everything"&&!selecting)item{DownloadOverview102(tasks)}'),
    ('else if(filtered.isEmpty())item{EmptyModule(Icons.Default.Download,"No downloads","Add a download or change the filters.")}',
     'else if(filtered.isEmpty())item{Column(horizontalAlignment=Alignment.CenterHorizontally){EmptyModule(Icons.Default.Download,if(tasks.isEmpty())"No downloads yet" else "No matching downloads",if(tasks.isEmpty())"Add a download to get started." else "Try another status, file type or search.");if(tasks.isNotEmpty()&&(selected!=0||fileType!="Everything"))TextButton(onClick={onSelect(0);onType("Everything")}){Text("Show all downloads")}}}'),
])
edit("Settings102.kt", [
    ('"internet connection cellular mobile data battery standard high speed bandwidth limit queue"',
     '"internet connection cellular mobile data battery standard high speed bandwidth limit queue speed profile wifi failover"'),
    ('        val words=query.trim().lowercase().split(Regex("\\\\s+")).filter{it.isNotEmpty()}\n        return (everyday+advanced).filter { row->words.all{it in ("${row.title} ${row.summary} ${row.terms}").lowercase()} }',
     '        return (everyday+advanced).mapNotNull{row->UiRulesPhase5.score(query,row.title,row.summary,row.terms)?.let{row to it}}.sortedByDescending{it.second}.map{it.first}'),
    ('SettingsLinks102(SettingsRoutes102.advanced,onOpen);return',
     'SettingsLinks102(SettingsRoutes102.advanced.filter{it.id !in UiRulesPhase5.related.values.flatten()},onOpen);return'),
    ('        "downloads"->{\n', '        "downloads"->{\n'),
    ('            DiagnosticsExportPanel()\n        }\n    }\n}',
     '            DiagnosticsExportPanel()\n        }\n    }\n    val related=UiRulesPhase5.related[section].orEmpty()\n    if(related.isNotEmpty()){\n        Text("More in "+SettingsRoutes102.title(section),style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)\n        SettingsLinks102(related.mapNotNull{id->SettingsRoutes102.advanced.firstOrNull{it.id==id}},onOpen)\n    }\n}'),
])
edit("FileLibrary.kt", [
    ('var selecting by rememberSaveable{mutableStateOf(false)}\n    var selection by remember{mutableStateOf(setOf<String>())}',
     'var selecting by rememberSaveable(query,category,source){mutableStateOf(false)}\n    var selection by remember(query,category,source){mutableStateOf(setOf<String>())}'),
    ('    val selectedRows=entries.filter{it.managed&&it.key in selection}',
     '    val selectedRows=visible.filter{it.managed&&it.key in selection}\n    LaunchedEffect(visible){selection=UiRulesPhase5.visibleSelection(selection,visible.filter{it.managed}.map{it.key}.toSet())}'),
    ('Text("${entries.size} files",style=MaterialTheme.typography.titleMedium)',
     'Text(if(visible.size==entries.size)"${entries.size} files" else "${visible.size} of ${entries.size} files",style=MaterialTheme.typography.titleMedium)'),
    ('IconButton(onClick={menu=true}){Icon(Icons.Default.MoreVert,"File tools")}',
     'TextButton(onClick={menu=true},contentPadding=PaddingValues(horizontal=8.dp)){Text("Tools");Icon(Icons.Default.ArrowDropDown,null,Modifier.size(18.dp))}'),
    ('placeholder={Text("Search all files")}', 'placeholder={Text("Search files")}'),
    ('Text(if(category=="All"&&source=="Everywhere")"All files" else if(source=="Everywhere")category else if(category=="All")source else "$source · $category",',
     'Text(if(category=="All")"All types" else category,'),
    ('                HorizontalDivider()\n                Text("Location",Modifier.padding(horizontal=16.dp,vertical=8.dp),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)\n                FileViewRules102.sources.forEach{v->DropdownMenuItem(text={Text(v)},onClick={source=v;filterMenu=false},trailingIcon={if(source==v)Icon(Icons.Default.Check,null)})}\n                DropdownMenuItem(text={Text("Clear filters")},onClick={source="Everywhere";category="All";filterMenu=false})',
     '                DropdownMenuItem(text={Text("Clear filters")},onClick={source="Everywhere";category="All";filterMenu=false})'),
    ('    if(selecting){\n        Surface(color=MaterialTheme.colorScheme.secondaryContainer',
     '    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){\n        FileViewRules102.sources.forEach{v->FilterChip(selected=source==v,onClick={source=v},label={Text(UiRulesPhase5.sourceLabel(v))})}\n    }\n    if(selecting){\n        Surface(color=MaterialTheme.colorScheme.secondaryContainer'),
])
shutil.copyfile(base / "UiRulesPhase5.kt", root / "UiRulesPhase5.kt")
test_root = root.parents[4] / "test/java/com/ddownloader/app"
# Main source root is app/src/main/java/com/ddownloader/app; use app/src/test explicitly.
test_root = root.parents[3].parent / "test/java/com/ddownloader/app"
test_root.mkdir(parents=True, exist_ok=True)
shutil.copyfile("tests/UiRulesPhase5Test.kt", test_root / "UiRulesPhase5Test.kt")
print("Phase 5 UI overlay applied:", root, "tests:", test_root)
