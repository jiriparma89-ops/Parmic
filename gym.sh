set -euo pipefail
pkg=cz.parma.fit.preview
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1 || test "$(adb shell getprop ro.boot.qemu | tr -d '\r')" = 1
adb install dist/Parmic-Preview.apk
dir=shared_prefs
adb shell run-as "$pkg" mkdir -p "$dir"
echo "<map/>" >guided_session_v1.xml
screen() {
 adb shell uiautomator dump /sdcard/day.xml
 adb exec-out cat /sdcard/day.xml >day.xml
}
touch_label() {
 python3 - "$1" <<'PY' >pt
import re,sys,xml.etree.ElementTree as ET
items=list(ET.parse("day.xml").iter("node"))
button=next((n for n in items if sys.argv[1] in (n.get("text","").lower(),n.get("content-desc","").lower())),None)
if button is None: raise ValueError([n.get('text') for n in items])
x,y,r,b=map(int,re.findall('[0-9]+',button.get('bounds')))
print((x+r)//2,(y+b)//2)
PY
 read -r tx ty <pt
 adb shell input tap "$tx" "$ty"
 sleep 1
}
adb shell wm size 900x1600
adb shell wm density 450
adb shell settings put system font_scale 1.30
sleep 2
adb shell am start -W -n "$pkg/cz.parma.fit.MainActivity"
sleep 5
screen
adb exec-out screencap -p >small.png
grep -q 'Začít trénink' day.xml
touch_label "začít trénink"
sleep 2
adb shell dumpsys activity service "$pkg/cz.parma.fit.TrainingService" | grep 'interval='
adb shell am force-stop "$pkg"
adb shell settings put system font_scale 1.0
adb shell wm size reset
adb shell wm density reset
sleep 3
echo PASS navigation, themes and small size
adb shell am force-stop "$pkg"
trap 'adb logcat -d -s AndroidRuntime:E; adb logcat -d | grep -Ei "Toast|Exception.*parma|parma.*Exception" | tail -15 || true' EXIT
python3 - <<'PY'
import json,xml.etree.ElementTree as ET
root=ET.parse('guided_session_v1.xml')
steps=[dict(title=('Pauza' if i%2 else 'Ramena')+' • kolo '+str(i//2+1)+'/3',seconds=40 if i==2 else 6,description='Pomalu kruž rameny.' if i%2==0 else 'Uvolni ramena.', move='shoulder-rolls' if i%2==0 else '') for i in range(6)]
ET.SubElement(root.getroot(),'string',name='running').text=json.dumps(dict(version=1,boot=1,saved=0,since=-1,title='Průvodce',note='Test na emulátoru',day='2026-12-25',steps=steps))
root.write('timer.xml',encoding='utf-8')
PY
adb shell -T run-as "$pkg" tee "$dir/guided_session_v1.xml" <timer.xml >/dev/null
adb shell am start -W -n "$pkg/cz.parma.fit.MainActivity"
sleep 3
adb shell uiautomator dump /sdcard/paused.xml
adb exec-out cat /sdcard/paused.xml >paused.xml
cp paused.xml day.xml
touch_label "pás / kolo"
screen
if grep -q "GOT IT" day.xml; then touch_label "got it"; fi
screen
grep -q 'Hlas a vibrace' day.xml
adb exec-out screencap -p >gym.png
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
sleep 5
screen
adb exec-out screencap -p >wide.png
grep -q 'Hlas a vibrace' day.xml
grep -q 'Pokračovat' day.xml
touch_label "pokračovat"
x=$tx
y=$ty
sleep 2
dump_timer() {
 adb shell dumpsys activity service "$pkg/cz.parma.fit.TrainingService" | grep 'interval='
}
dump_timer | tee before
adb shell input keyevent KEYCODE_SLEEP
sleep 16
adb shell dumpsys power | grep -E 'mWakefulness=(Asleep|Dozing)'
dump_timer | tee asleep
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
sleep 2
dump_timer | tee awake
python3 - <<'PY'
import re
def values(path):
 s=open(path).read()
 assert 'wake=true' in s
 return [int(re.search(key+'=([0-9]+)',s)[1]) for key in ['interval','cues']]
a,b,c=map(values,['before','asleep','awake'])
assert b[0]>=a[0]+2 and b[1]>=a[1]+2 and c[0]>=b[0]
print('PASS screen off and resume',a,b,c)
PY
adb exec-out screencap -p >timer.png
adb shell input tap "$x" "$y"
sleep 2
adb exec-out run-as "$pkg" cat "$dir/guided_session_v1.xml" >after.xml
python3 - <<'PY'
import json,xml.etree.ElementTree as ET
root=ET.parse('after.xml')
obj=json.loads(root.find(".//string[@name='running']").text)
assert obj['since']==-1 and obj['saved']>=16000
print('PASS pause',obj['saved'],root.find(".//string[@name='voiceStatus']").text)
PY
