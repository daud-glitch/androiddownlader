from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
def edit(file,a,b):
 p=root/file;s=p.read_text();assert a in s,(file,a[:150]);p.write_text(s.replace(a,b,1))
p=root/'AppearanceOptions.kt';s=p.read_text()
a='    val base=MaterialTheme.colorScheme'
assert a in s
s=s.replace(a,'''    val c=LocalContext.current
    val styleRevision by UiPrefs.version.collectAsState()
    val style=remember(styleRevision){StylePrefs019.read(c)}
    val base=MaterialTheme.colorScheme''',1)
# Typography uses existing font scale plus selected family; keep accessibility system font scaling.
s=s.replace('remember(t,f){t.copy(','remember(t,f,style.font){t.copy(')
import re
s=re.sub(r'(t\.(?:bodyLarge|bodyMedium|bodySmall|titleLarge|titleMedium|labelLarge)\.copy\()fontSize=',r'\1fontFamily=styleFont019(style.font),fontSize=',s)
s=s.replace('        labelLarge=t.labelLarge.copy(','''        headlineSmall=t.headlineSmall.copy(fontFamily=styleFont019(style.font),fontSize=t.headlineSmall.fontSize*f,lineHeight=t.headlineSmall.lineHeight*f),
        labelSmall=t.labelSmall.copy(fontFamily=styleFont019(style.font),fontSize=t.labelSmall.fontSize*f,lineHeight=t.labelSmall.lineHeight*f),
        titleSmall=t.titleSmall.copy(fontFamily=styleFont019(style.font),fontSize=t.titleSmall.fontSize*f,lineHeight=t.titleSmall.lineHeight*f),
        labelLarge=t.labelLarge.copy(''',1)
a='    MaterialTheme(colorScheme=if(accent==null)base else base.copy('
assert a in s
s=s.replace(a,'    CompositionLocalProvider(LocalStyle019 provides style){\n'+a,1)
a='typography=typography,content=content)\n}'
assert a in s
s=s.replace(a,'typography=typography,content=content)\n    }\n}',1)
# Existing HEX input gets a live local swatch before Apply.
a='    TextButton(enabled=hex.matches(Regex("#[0-9A-Fa-f]{6}"))'
assert a in s
s=s.replace(a,'''    if(hex.matches(Regex("#[0-9A-Fa-f]{6}"))){
        val draftColor=Color(android.graphics.Color.parseColor(hex))
        Surface(color=draftColor,shape=RoundedCornerShape(10.dp),modifier=Modifier.fillMaxWidth()){
            Text("Accent preview",Modifier.padding(12.dp),color=if(draftColor.luminance()>0.179f)Color.Black else Color.White)
        }
    }
'''+a,1)
s=s.replace('import androidx.compose.foundation.layout.*','import androidx.compose.foundation.layout.*\nimport androidx.compose.foundation.shape.RoundedCornerShape',1)
p.write_text(s)
edit('MainActivity.kt','AppearanceOptionsPanel()\n                UiOptionsPanel()','AppearanceOptionsPanel()\n                AdvancedStylePanel019(onTheme)\n                key(UiPrefs.version.collectAsState().value){UiOptionsPanel()}')
# One-handed mode keeps existing bottom-nav customization and adds a drawer shortcut.
edit('MainActivity.kt','if(nav.bottomNav) NavigationBar {','if(nav.bottomNav || LocalStyle019.current.oneHand) NavigationBar {\n                if(LocalStyle019.current.oneHand)NavigationBarItem(selected=false,onClick={scope.launch{drawer.open()}},icon={Icon(Icons.Default.Menu,"Open navigation")},label={Text("Menu")})')
p=root/'MainActivity.kt';s=p.read_text()
s=s.replace('shape=androidx.compose.foundation.shape.RoundedCornerShape(14.dp))','shape=CardShape019())')
s=s.replace('Modifier.padding(if(AppearancePrefs.state.collectAsState().value.compact)8.dp else 16.dp)','Modifier.padding(CardPadding019())')
s=s.replace('when(t.state){"Failed"->MaterialTheme.colorScheme.error;"Completed"->androidx.compose.ui.graphics.Color(0xFF059669);"Paused"->androidx.compose.ui.graphics.Color(0xFFD97706);else->MaterialTheme.colorScheme.primary}','StatusColor019(t.state)')
s=s.replace('theme light dark AMOLED system accent color text size compact layout','theme light dark AMOLED system accent color text size compact layout radius corners density monochrome typography one handed navigation progress status preset')
p.write_text(s)
p=root/'CompactPremium.kt';s=p.read_text()
a='    Box(Modifier.size(size.dp).background(color,RoundedCornerShape(10.dp)),contentAlignment=Alignment.Center){Icon(icon,null,tint=Color.White,modifier=Modifier.size(21.dp))}'
assert a in s
s=s.replace(a,'''    val mono=LocalStyle019.current.monochrome
    val bg=if(mono)MaterialTheme.colorScheme.surfaceVariant else color
    val fg=if(mono)MaterialTheme.colorScheme.onSurfaceVariant else Color.White
    Box(Modifier.size(size.dp).background(bg,RoundedCornerShape(10.dp)),contentAlignment=Alignment.Center){Icon(icon,null,tint=fg,modifier=Modifier.size(21.dp))}''')
p.write_text(s)
p=root/'Dashboard017.kt';s=p.read_text().replace('shape=RoundedCornerShape(18.dp)','shape=CardShape019()').replace('shape=RoundedCornerShape(14.dp)','shape=CardShape019()').replace('Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(6.dp))','Column(Modifier.padding(CardPadding019()),verticalArrangement=Arrangement.spacedBy(6.dp))')
s=s.replace('val tint=when(t.state){"Completed"->Color(0xFF059669);"Failed"->MaterialTheme.colorScheme.error;"Paused"->Color(0xFFB45309);else->MaterialTheme.colorScheme.primary}','val tint=StatusColor019(t.state)')
s=s.replace('Text(tasks.count{it.state==state}.toString(),style=MaterialTheme.typography.titleMedium,color=color)','Text(tasks.count{it.state==state}.toString(),style=MaterialTheme.typography.titleMedium,color=StatusColor019(state))')
p.write_text(s)
p=root/'PremiumSettings.kt';s=p.read_text().replace('shape=RoundedCornerShape(14.dp)','shape=CardShape019()');p.write_text(s)
p=root/'SettingsArchive.kt';s=p.read_text()
a='"General" to "awake",'
assert a in s
s=s.replace(a,a+'\n        "Appearance" to "style_radius style_density style_mono style_font style_status style_one_hand style_preset dashboard_layout dashboard_graph",',1)
s=s.replace('private val boolKeys=("','private val boolKeys=("style_mono style_one_hand ',1)
a='private fun validExtra(k:String,v:Any):Boolean{'
assert a in s
s=s.replace(a,a+'\n        if(k.startsWith("style_")||k=="dashboard_layout")return StyleRules019.valid(k,v)',1)
s=s.replace('ExtraPrefs.awake.value=ExtraPrefs.bool(c,"awake",false)\n        val a=','ExtraPrefs.awake.value=ExtraPrefs.bool(c,"awake",false)\n        DashboardPrefs.revision.value++;UiPrefs.version.value++\n        val a=',1)
s=s.replace('if(category=="Appearance")AppearancePrefs.save(c,AppearanceOptions())','if(category=="Appearance")StylePrefs019.reset(c)\n        if(category=="Navigation"){UiPrefs.version.value++}')
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text();assert 'versionCode = 42' in s;p.write_text(s.replace('versionCode = 42','versionCode = 43').replace('versionName = "0.9.18"','versionName = "0.9.19"'))
test=p.parent/'src/test/java/com/ddownloader/app/Style019Test.kt'
test.write_text('''package com.ddownloader.app
import org.junit.Test
import org.junit.Assert.*
class Style019Test{
    @Test fun ranges(){
        assertEquals(4,StyleRules019.radius(-1))
        assertEquals(24,StyleRules019.radius(100))
        assertEquals(8,StyleRules019.padding(0))
        assertEquals(16,StyleRules019.padding(2))
        assertTrue(StyleRules019.valid("style_radius",14))
        assertFalse(StyleRules019.valid("style_radius",100))
        assertFalse(StyleRules019.valid("style_mono",1))
        assertTrue(StyleRules019.valid("style_mono",true))
        assertFalse(StyleRules019.valid("dashboard_layout",3))
        assertFalse(StyleRules019.valid("unknown",true))
    }
}
''')
