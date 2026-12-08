from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
def edit(file,a,b):
 p=root/file;s=p.read_text();assert a in s,(file,a[:100]);p.write_text(s.replace(a,b,1))
edit('Transfers.kt','root=File(c.filesDir,"transfers").apply { mkdirs() }','root=File(c.filesDir,"transfers").apply { mkdirs() }\n        WidgetUpdates024.start(appContext)')
edit('MainActivity.kt','setContent { DDownloader() }','WidgetLaunch024.consume(intent)\n        setContent { DDownloader() }')
edit('MainActivity.kt','    override fun onCreate(savedInstanceState: Bundle?) {','    override fun onNewIntent(intent:android.content.Intent){super.onNewIntent(intent);setIntent(intent);WidgetLaunch024.consume(intent)}\n    override fun onCreate(savedInstanceState: Bundle?) {')
edit('MainActivity.kt','var urls by rememberSaveable { mutableStateOf("") }','''var urls by rememberSaveable { mutableStateOf("") }
    val widgetRequest by WidgetLaunch024.requests.collectAsState()
    LaunchedEffect(widgetRequest){if(widgetRequest>0){page=Page.Downloads;urls="";addMode="Add URL";WidgetLaunch024.requests.value=0}}''')
edit('DurableQueue.kt','val n=Notification.Builder(c,"scheduled_http")','val builder=Notification.Builder(c,"scheduled_http")')
p=root/'DurableQueue.kt';s=p.read_text()
a='        return ForegroundInfo(10000+(t.id.hashCode() and 0x3fffffff),n,'
assert a in s
# Existing builder ends in build(); remove only that final build.
i=s.index('val builder=Notification.Builder(c,"scheduled_http")');j=s.index(a,i)
part=s[i:j].rstrip();assert part.endswith('.build()')
s=s[:i]+part[:-8]+'\n        val n=Notification024.decorate(c,builder,t).build()\n'+s[j:]
p.write_text(s)
# update grouping from transfer state observer rather than timers
p=root/'WidgetNotification024.kt'
# receiver retry only for failed tasks
edit('TransferActions.kt','if(action!="pause"&&action!="resume")return','if(action!="pause"&&action!="resume"&&action!="retry")return')
edit('TransferActions.kt','}else if(action=="resume"&&t.state=="Paused"){','}else if((action=="resume"&&t.state=="Paused")||(action=="retry"&&t.state=="Failed")){')
edit('TransferActions.kt','Transfers.start(c,"resume",id)','c.getSystemService(NotificationManager::class.java).cancel(id.hashCode() xor 0x40000000)\n            Transfers.start(c,"resume",id)')
edit('PlayerScheduleAlerts.kt','if(ExtraPrefs.bool(c,"notify_group",true))builder.setGroup("dd_http_terminal")','if(!success&&ExtraPrefs.bool(c,"notify_retry",true))builder.addAction(Notification.Action.Builder(null,"Retry",TransferNotificationActions.action(c,t.id,"retry")).build())\n        builder.setVisibility(Notification.VISIBILITY_PRIVATE)')
edit('PlayerScheduleAlerts.kt','Text("Android controls notification sound and vibration.','WidgetNotificationPanel024()\n    Text("Android controls notification sound and vibration.')
p=root/'SettingsArchive.kt';s=p.read_text().replace('private val boolKeys=("','private val boolKeys=("notify_eta notify_retry ',1).replace('notify_pause_action",','notify_pause_action notify_eta notify_retry",',1);p.write_text(s)
app=next(Path('source').rglob('app/build.gradle.kts')).parent
manifest=app/'src/main/AndroidManifest.xml';s=manifest.read_text()
s=s.replace('</application>','''<receiver android:name=".CompactWidget024" android:exported="false"><intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE"/></intent-filter><meta-data android:name="android.appwidget.provider" android:resource="@xml/dd_widget_compact_info"/></receiver>
<receiver android:name=".DashboardWidget024" android:exported="false"><intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE"/></intent-filter><meta-data android:name="android.appwidget.provider" android:resource="@xml/dd_widget_dashboard_info"/></receiver>
</application>''')
manifest.write_text(s)
res=app/'src/main/res'
for folder in ['layout','xml','drawable','values','values-night']:(res/folder).mkdir(exist_ok=True)
for night in [False,True]:
 (res/('values-night' if night else 'values')/'widget_colors.xml').write_text('<resources><color name="dd_widget_bg">'+('#152238' if night else '#EFF4FC')+'</color><color name="dd_widget_fg">'+('#FFFFFF' if night else '#172B4D')+'</color><color name="dd_widget_accent">'+('#83CAFF' if night else '#1765D6')+'</color></resources>')
(res/'drawable/dd_widget_bg.xml').write_text('<shape xmlns:android="http://schemas.android.com/apk/res/android"><solid android:color="@color/dd_widget_bg"/><corners android:radius="18dp"/></shape>')
for kind in ['compact','dashboard']:
 large=kind=='dashboard'
 (res/'xml'/('dd_widget_'+kind+'_info.xml')).write_text('<appwidget-provider xmlns:android="http://schemas.android.com/apk/res/android" android:minWidth="'+('250' if large else '110')+'dp" android:minHeight="110dp" android:targetCellWidth="'+('4' if large else '2')+'" android:targetCellHeight="2" android:updatePeriodMillis="0" android:initialLayout="@layout/dd_widget_'+kind+'" android:resizeMode="horizontal|vertical" android:widgetCategory="home_screen"/>')
 def text(id,content,size):
  return '<TextView android:id="@+id/'+id+'" android:layout_width="match_parent" android:layout_height="wrap_content" android:text="'+content+'" android:textColor="@color/dd_widget_fg" android:textSize="'+str(size)+'sp" android:maxLines="1"/>'
 layout='<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android" android:id="@+id/widget_root" android:orientation="vertical" android:layout_width="match_parent" android:layout_height="match_parent" android:background="@drawable/dd_widget_bg" android:padding="10dp">'+text('widget_title','DDownloader',14)+text('widget_active','0 active',18)+text('widget_speed','0 B/s',14)
 if large:layout+=text('widget_counts','0 queued · 0 done',12)+'<ProgressBar android:id="@+id/widget_progress" style="?android:attr/progressBarStyleHorizontal" android:layout_width="match_parent" android:layout_height="8dp" android:max="100"/>'
 layout+='<TextView android:id="@+id/widget_add" android:layout_width="match_parent" android:layout_height="wrap_content" android:minHeight="32dp" android:gravity="center" android:text="+ Add URL" android:textColor="@color/dd_widget_accent" android:textSize="14sp"/></LinearLayout>'
 (res/'layout'/('dd_widget_'+kind+'.xml')).write_text(layout)
p=app/'build.gradle.kts';s=p.read_text();assert 'versionCode = 47' in s;p.write_text(s.replace('versionCode = 47','versionCode = 48').replace('versionName = "0.9.23"','versionName = "0.9.24"'))
test=app/'src/test/java/com/ddownloader/app/Notification024Test.kt'
test.write_text('''package com.ddownloader.app
import org.junit.Test
import org.junit.Assert.*
class Notification024Test{
 @Test fun progress(){assertEquals(50,NotificationRules024.percent(50,100));assertNull(NotificationRules024.percent(10,-1));assertEquals(100,NotificationRules024.percent(200,100));assertTrue(NotificationRules024.retry("Failed"));assertFalse(NotificationRules024.retry("Completed"))}
}
''')
