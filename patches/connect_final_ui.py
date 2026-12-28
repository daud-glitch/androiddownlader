from pathlib import Path
import shutil
import xml.etree.ElementTree as ET
root=next(Path("source").rglob("MainActivity.kt")).parent
p=root/"ConnectTransfers102.kt"
s=p.read_text()
def edit(old,new):
    global s
    assert s.count(old)==1,(old[:100],s.count(old))
    s=s.replace(old,new,1)
edit('    var sending by mutableStateOf(false); private set','    var sending by mutableStateOf(false); private set\n    var receiving by mutableStateOf(false); private set')
edit('''        launch{
            try{
                while(receiveQueue.isNotEmpty()&&!pause.get()){''','''        launch{
            receiving=true
            try{
                while(receiveQueue.isNotEmpty()&&!pause.get()){''')
edit('''            }finally{activeReceiveId=null}''','''            }finally{activeReceiveId=null;receiving=false}''')
p.write_text(s)
p=root/"RemoteConnect031.kt"
s=p.read_text()
edit('setBeepEnabled(false);setOrientationLocked(false)','setBeepEnabled(false);setCaptureActivity(ConnectPortraitCaptureActivity::class.java);setOrientationLocked(false)')
edit('''                    if(transfer!=null&&transfer.status.isNotBlank())RemoteCard031{
                        Text(transfer.status,style=MaterialTheme.typography.bodyMedium)
                        if(transfer.working){
                            TextButton(onClick={transfer.pause()}){Text("Pause transfer")}
                            Text("Keep DDownloader running while files transfer.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                        }''','''                    if(transfer!=null&&transfer.status.isNotBlank()&&(!(transfer.sending||transfer.receiving)||panel!="Files"))RemoteCard031{
                        Text(transfer.status,style=MaterialTheme.typography.bodyMedium)''')
edit('''                                    Text("Send to PC",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                                }''','''                                    Text("Send to PC",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                                }
                                if(transfer.sending){
                                    Text(transfer.status.ifBlank{"Sending files"},style=MaterialTheme.typography.bodyMedium)
                                    OutlinedButton(onClick={transfer.pause()},modifier=Modifier.fillMaxWidth()){Text("Pause send")}
                                }''')
edit('''                                    Text("Receive from PC",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                                }''','''                                    Text("Receive from PC",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                                }
                                if(transfer.receiving){
                                    Text(transfer.status.ifBlank{"Receiving files"},style=MaterialTheme.typography.bodyMedium)
                                    OutlinedButton(onClick={transfer.pause()},modifier=Modifier.fillMaxWidth()){Text("Pause receive")}
                                }''')
p.write_text(s)
(root/"ConnectPortraitCaptureActivity.kt").write_text("""package com.ddownloader.app

// Separate capture activity: leave the orientation of the rest of DDownloader unchanged.
class ConnectPortraitCaptureActivity : com.journeyapps.barcodescanner.CaptureActivity()
""")
main=root.parents[3].parent/"main"
manifest=main/"AndroidManifest.xml"
s=manifest.read_text()
anchor='        <activity android:name=".MainActivity"'
assert s.count(anchor)==1
s=s.replace(anchor,'        <activity android:name=".ConnectPortraitCaptureActivity" android:exported="false" android:screenOrientation="portrait" />\n'+anchor)
manifest.write_text(s)
ET.parse(manifest)
res=main/"res"
brand=res/"drawable-nodpi/dd_brand_original.webp"
assert brand.is_file()
brand.unlink()
shutil.copyfile("art/dd_blue_d.png",res/"drawable-nodpi/dd_brand_original.png")
# Replace the alternate in-app brand resource, preserving all existing references.
alternate=res/"drawable/dd_brand_icon.xml"
if alternate.exists():
    alternate.unlink()
    shutil.copyfile("art/dd_blue_d.png",res/"drawable-nodpi/dd_brand_icon.png")
shutil.copyfile("art/dd_blue_splash.png",res/"drawable-nodpi/dd_blue_splash.png")
for folder in ["values","values-v27","values-v31"]:
    p=res/folder/"styles.xml"
    s=p.read_text()
    assert s.count("@drawable/dd_connect_splash")==1
    s=s.replace("@drawable/dd_connect_splash","@drawable/dd_blue_splash").replace('<item name="windowSplashScreenBackground">#F5F8FD</item>','<item name="windowSplashScreenBackground">#FFFFFF</item>')
    p.write_text(s)
    ET.parse(p)
print("Final UI: portrait capture, inline pause controls, blue D brand and white native launch")
