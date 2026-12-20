"""Exercise the debug build on a clean Android emulator and capture its actual screens."""
import pathlib, re, subprocess, time
import xml.etree.ElementTree as ET

out=pathlib.Path('android-ui')
out.mkdir(exist_ok=True)
def shell(*args):
    return subprocess.check_output(['adb','shell',*args],timeout=25).decode('utf8','replace')
def screen(label):
    (out/(label+'.png')).write_bytes(subprocess.check_output(['adb','exec-out','screencap','-p'],timeout=15))
def wait_for(label,tap=False):
    last=[]
    for attempt in range(8):
        time.sleep(1)
        try:
            shell('uiautomator','dump','/sdcard/window.xml')
            tree=ET.fromstring(shell('cat','/sdcard/window.xml'))
        except (ET.ParseError,subprocess.SubprocessError):
            continue
        last=[(node.get('text'),node.get('content-desc')) for node in tree.iter('node')]
        for node in tree.iter('node'):
            if label not in (node.get('text'),node.get('content-desc')):continue
            if tap:
                a,b,c,d=map(int,re.findall(r'\d+',node.get('bounds')))
                shell('input','tap',str((a+c)//2),str((b+d)//2))
            print('PASS',label,flush=True)
            return
    screen('failure')
    raise RuntimeError((label,last[:45]))
shell('am','start','-W','-n','tech.ddowloader.www/com.ddownloader.app.MainActivity')
time.sleep(.4)
screen('00-launch')
time.sleep(.42)
screen('00-splash')
time.sleep(3)
wait_for('Add link')
screen('01-queue')
wait_for('Settings',True)
wait_for('Block browser ads')
screen('02-settings')
wait_for('Browser & media',True)
wait_for('Show media bar during playback')
screen('03-browser-settings')
wait_for('All settings',True)
wait_for('Downloads',True)
wait_for('Connections and speed')
screen('04-download-settings')
wait_for('All settings',True)
wait_for('Browser',True)
wait_for('Browser protection',True)
wait_for('Block known ads')
screen('05-browser-shield')
