from pathlib import Path
root=next(Path('source').rglob('FileLibrary.kt')).parent
p=root/'FileLibrary.kt';s=p.read_text()
s=s.replace('import androidx.compose.foundation.layout.*','import androidx.compose.foundation.layout.*\nimport androidx.compose.foundation.lazy.LazyColumn\nimport androidx.compose.foundation.lazy.items',1)
a='    val visible=files.filter'
assert a in s
s=s.replace(a,'''    var thumbnails by remember{mutableStateOf(ExtraPrefs.bool(c,"library_thumbnails",true))}
    var properties by remember{mutableStateOf<File?>(null)}
    var pageLimit by remember(query,category,sort,grid,descending){mutableIntStateOf(40)}
    val visible=files.filter''',1)
a='(category=="All"||LibraryRules.category(it.name)==category)&&it.name.contains(query,true)'
assert a in s
s=s.replace(a,'LibraryRules021.matches(it.name,it.length(),category,query)',1)
a='Text("File library",style=MaterialTheme.typography.headlineSmall);AuthorizedFolderPanel();val volume=android.os.StatFs(c.filesDir.path);StorageVisual(volume.availableBytes,volume.totalBytes);'
assert a in s
s=s.replace(a,'''val volume=android.os.StatFs(c.filesDir.path)
        LibraryDashboard021(files,available,volume.totalBytes,category,{category=it})
        AuthorizedFolderPanel()
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
            Text("Show thumbnails",Modifier.weight(1f));Switch(thumbnails,{thumbnails=it;ExtraPrefs.put(c,"library_thumbnails",it)})
        }
        ''',1)
s=s.replace('"Apps","Torrents","Other")','"Apps","Torrents","Other","Large")')
s=s.replace('if(grid) visible.chunked(2).forEach','if(grid) visible.take(pageLimit).chunked(2).forEach')
s=s.replace('else visible.forEach{f->key(f.path)','else visible.take(pageLimit).forEach{f->key(f.path)')
s=s.replace('FileTypeIcon(f.name);Text(f.name,maxLines=2)','LibraryThumbnail021(f,thumbnails,72);Text(f.name,maxLines=2)')
s=s.replace('FileTypeIcon(f.name);Column(Modifier.weight(1f).padding(8.dp))','LibraryThumbnail021(f,thumbnails);Column(Modifier.weight(1f).padding(8.dp))')
s=s.replace('TextButton(enabled=!busy,onClick={rename=f;newName=f.name}){Text("Rename")}','TextButton(enabled=!busy,onClick={rename=f;newName=f.name}){Text("Rename")};TextButton(onClick={properties=f}){Text("Properties")};TextButton(onClick={external(f,true)}){Text("Share")}')
a='DropdownMenuItem(text={Text("Rename")}'
assert a in s
s=s.replace(a,'DropdownMenuItem(text={Text("Properties and checksum")},onClick={menu=false;properties=f});'+a,1)
a='    Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){Text("Import completed transfers"'
assert a in s
s=s.replace(a,'''    if(visible.size>pageLimit)TextButton(onClick={pageLimit+=40}){Text("Show more files ("+minOf(pageLimit,visible.size)+" / "+visible.size+")")}
    properties?.let{LibraryProperties021(it){properties=null}}
    StorageToolsPanel()
'''+a,1)
# Show completed transfers without importing duplicate copies automatically.
s=s.replace('tasks.filter{it.state=="Completed"}.forEach','tasks.filter{it.state=="Completed"}.asReversed().take(50).forEach',1)
s=s.replace('Text("Import completed transfers"','Text("Recent completed transfers — import to library"')
p.write_text(s)
p=root/'StorageTools.kt';s=p.read_text()
s=s.replace('var loading by remember{mutableStateOf(false)}','var loading by remember{mutableStateOf(false)}\n    var refreshToken by remember{mutableIntStateOf(0)}',1)
s=s.replace('LaunchedEffect(folder){','LaunchedEffect(folder,refreshToken){',1)
s=s.replace('FolderOperationsPanel(f,loading){folder=null;folder=f}','FolderOperationsPanel(f,loading){refreshToken++}',1)
p.write_text(s)
p=root/'SettingsArchive.kt';s=p.read_text().replace('private val boolKeys=("','private val boolKeys=("library_thumbnails ',1);p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 44' in s;p.write_text(s.replace('versionCode = 44','versionCode = 45').replace('versionName = "0.9.20"','versionName = "0.9.21"'))
test=p.parent/'src/test/java/com/ddownloader/app/Library021Test.kt'
test.write_text('''package com.ddownloader.app
import org.junit.Test
import org.junit.Assert.*
class Library021Test{
    @Test fun categoriesAndLarge(){
        assertTrue(LibraryRules021.matches("photo.jpg",100,"Images","PHOTO"))
        assertFalse(LibraryRules021.matches("photo.jpg",100,"Documents",""))
        assertTrue(LibraryRules021.large(100L*1024*1024))
        assertFalse(LibraryRules021.large(100L*1024*1024-1))
        assertTrue(LibraryRules021.matches("file.zip",LibraryRules021.LARGE,"Large","file"))
    }
}
''')
