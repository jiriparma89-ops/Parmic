set -euo pipefail
pkg=cz.parma.fit.preview
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1 || test "$(adb shell getprop ro.boot.qemu | tr -d '\r')" = 1
adb install old.apk
dir=shared_prefs
adb shell run-as "$pkg" mkdir -p "$dir"
cat > parma_fit.xml <<'XML'
<map>
<string name="shifts">{"2026-03-03":"D","2026-03-04":"SD"}</string>
<string name="foods">[{"day":"2026-03-03","time":"08:15","meal":"Snídaně","name":"Test","kcal":331,"protein":12}]</string>
<string name="workouts">[{"day":"2026-03-04","kind":"Kolo","minutes":27}]</string>
<string name="dailyGoal.2026-03-03">FITNESS:2110</string>
</map>
XML
echo '<map><string name="2026-03-04">83.75</string></map>' >parmic_manual_weight_kg.xml
echo '<map><string name="completed.2026-03-04">WALK:12</string><string name="effort.2026-03-04">RIGHT</string></map>' >guided_session_v1.xml
python3 - "$(adb shell date +%F)" <<'PY2'
import sys,datetime,xml.etree.ElementTree as ET,json
today=datetime.date.fromisoformat(sys.argv[1].strip())
tree=ET.parse("parmic_manual_weight_kg.xml")
for i in range(1,62):
 ET.SubElement(tree.getroot(),'string',name=str(today-datetime.timedelta(days=i))).text=str(round(83+i*0.04+i%4*0.08,2))
tree.write("parmic_manual_weight_kg.xml")
tree=ET.parse("parma_fit.xml")
item=tree.find(".//string[@name='foods']")
rows=json.loads(item.text)
item.text=json.dumps(rows+[dict(rows[0],day=str(today-datetime.timedelta(days=i)),kcal=390+i*3) for i in range(40)])
tree.write("parma_fit.xml")
PY2
for name in parma_fit parmic_manual_weight_kg guided_session_v1; do adb shell -T run-as "$pkg" tee "$dir/$name.xml" < "$name.xml" >/dev/null; done
for perm in READ_SLEEP READ_STEPS READ_HEART_RATE READ_EXERCISE READ_ACTIVE_CALORIES_BURNED; do adb shell pm grant "$pkg" android.permission.health.$perm || echo "grant unavailable"; done
for code in 28 29; do
 if [ "$code" = 29 ]; then adb install -r dist/Parmic-Preview.apk; fi
 adb shell dumpsys package "$pkg" > package$code
 grep "versionCode=$code " package$code
 grep -E 'health.READ_(SLEEP|STEPS|HEART_RATE|EXERCISE|ACTIVE_CALORIES_BURNED): granted=' package$code | sed 's@, flags=.*@@' | sort > permissions$code || true
 cat permissions$code
 test "$(grep -c 'granted=true' permissions$code)" = 5
 adb shell am start -W -n "$pkg/cz.parma.fit.MainActivity"
 sleep 6
 adb logcat -d -s AndroidRuntime:E
 adb shell pidof "$pkg"
 adb shell am force-stop "$pkg"
 for name in parma_fit parmic_manual_weight_kg guided_session_v1; do
  adb exec-out run-as "$pkg" cat "$dir/$name.xml" > "$name$code.xml"
 done
done
cmp permissions28 permissions29
python3 - <<'PY'
import xml.etree.ElementTree as ET
for name in ['parma_fit','parmic_manual_weight_kg','guided_session_v1']:
 def fields(s): return {x.get('name'):x.text for x in ET.parse(name+s+'.xml').getroot()}
 for key,value in fields('').items():
  assert value==fields('28')[key]==fields('29')[key]
  print(key,'PASS')
PY
# Synthetic paused workout in isolated emulator storage. No modification of a real device.
adb shell am start -W -n "$pkg/cz.parma.fit.MainActivity"
sleep 5
screen() {
 adb shell uiautomator dump /sdcard/day.xml
 adb exec-out cat /sdcard/day.xml >day.xml
}
touch_label() {
 python3 - "$1" <<'PY' >pt
import re,sys,xml.etree.ElementTree as ET
items=list(ET.parse("day.xml").iter("node"))
button=next((n for n in items if sys.argv[1] == n.get('text','').lower()),None)
if button is None: raise ValueError([n.get('text') for n in items])
x,y,r,b=map(int,re.findall('[0-9]+',button.get('bounds')))
print((x+r)//2,(y+b)//2)
PY
 read -r tx ty <pt
 adb shell input tap "$tx" "$ty"
 sleep 1
}
screen
adb exec-out screencap -p >home.png
adb shell input swipe 500 1450 500 400 650
sleep 1
adb exec-out screencap -p >agenda.png
adb shell input swipe 500 380 500 1900 205
sleep 2

trap 'adb logcat -d -s AndroidRuntime:E' EXIT
grep -q 'PŘIPRAVENOST PARMICU' day.xml
touch_label "světlý režim"
sleep 3
screen
adb exec-out screencap -p >light.png
grep -qi 'tmavý režim' day.xml
touch_label "tmavý režim"
sleep 3
screen
touch_label "začít trénink"
sleep 2
adb exec-out screencap -p >start.png
adb shell dumpsys activity service "$pkg/cz.parma.fit.TrainingService" | grep 'interval='
width=$(adb shell wm size | head -1 | sed 's/.*: //;s/x.*//')
adb shell input tap "$((width/2))" "$((width*257/305))"
sleep 2
screen
grep -q Pokračovat day.xml
echo PASS one tap start and pause
adb shell am force-stop "$pkg"
adb shell -T run-as "$pkg" tee "$dir/guided_session_v1.xml" <guided_session_v1.xml >/dev/null
adb shell am start -W -n "$pkg/cz.parma.fit.MainActivity"
sleep 4
screen
touch_label "statistiky"
sleep 8
screen
adb exec-out screencap -p >stats.png
grep -q 'Můj pokrok' day.xml
touch_label "90 dní"
screen
adb exec-out screencap -p >long.png
touch_label "7 dní"
screen
touch_label "strava"
screen
adb exec-out screencap -p >food.png
grep -q 'Přidat jídlo' day.xml
adb shell am force-stop "$pkg"
adb shell wm size 900x1600
adb shell wm density 450
adb shell am start -W -n "$pkg/cz.parma.fit.MainActivity"
sleep 5
screen
adb exec-out screencap -p >small.png
grep -q 'PŘIPRAVENOST PARMICU' day.xml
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
python3 - <<'PY' >point
import re,xml.etree.ElementTree as ET
button=next(n for n in ET.parse("paused.xml").iter("node") if n.get('text','').lower()=='pokračovat')
x,y,r,b=map(int,re.findall('[0-9]+',button.get('bounds')))
print((x+r)//2,(y+b)//2)
PY
read -r x y <point
adb shell input tap "$x" "$y"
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
