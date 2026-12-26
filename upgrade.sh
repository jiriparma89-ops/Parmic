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
for name in parma_fit parmic_manual_weight_kg guided_session_v1; do adb shell -T run-as "$pkg" tee "$dir/$name.xml" < "$name.xml" >/dev/null; done
for perm in READ_SLEEP READ_STEPS READ_HEART_RATE READ_EXERCISE READ_ACTIVE_CALORIES_BURNED; do adb shell pm grant "$pkg" android.permission.health.$perm || echo "grant unavailable"; done
for code in 27 28; do
 if [ "$code" = 28 ]; then adb install -r dist/Parmic-Preview.apk; fi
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
cmp permissions27 permissions28
python3 - <<'PY'
import xml.etree.ElementTree as ET
for name in ['parma_fit','parmic_manual_weight_kg','guided_session_v1']:
 def fields(s): return {x.get('name'):x.text for x in ET.parse(name+s+'.xml').getroot()}
 for key,value in fields('').items():
  assert value==fields('27')[key]==fields('28')[key]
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
button=next((n for n in items if sys.argv[1] in n.get('text','').lower()),None)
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
touch_label "dnes fyzicky náročný den"
screen
grep -q 'Náročný den • zrušit' day.xml
grep -q 'Dnes regenerace' day.xml
touch_label 'můj den • plán'
screen
adb exec-out screencap -p >agenda.png
grep -q 'POHYB A ODPOČINEK' day.xml
grep -q 'JÍDLA' day.xml
adb shell input keyevent KEYCODE_BACK
sleep 1
screen
touch_label 'náročný den • zrušit'
screen
grep -q 'Dnes fyzicky náročný den' day.xml
echo 'PASS load toggle, agenda, recovery and undo'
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
adb shell input tap "$x" "$y"
sleep 1
# No ANT services installed on this emulator. Verify the actual unavailable-device branch.
width=$(adb shell wm size | head -1 | sed 's/.*: //;s/x.*//')
adb shell input tap "$x" "$((y+43*width/350))"
sleep 1
adb exec-out screencap -p >prompt.png
adb shell input keyevent KEYCODE_DPAD_RIGHT KEYCODE_DPAD_RIGHT KEYCODE_DPAD_CENTER
sleep 2
adb exec-out screencap -p >unavailable.png
dump_timer | grep 'wake=true'
adb shell input tap "$x" "$y"
sleep 2
adb shell uiautomator dump /sdcard/check.xml
adb exec-out cat /sdcard/check.xml >check.xml
grep -q 'Chybí služba ANT+' check.xml || grep -q 'Pauza • tep se nesleduje' check.xml
for swipe in {1..15}; do
 if python3 - <<'PY' >pt
import re,xml.etree.ElementTree as ET
for node in ET.parse("check.xml").iter("node"):
 if 'kontrola připojení' in node.get('text','').lower():
  x,y,r,b=map(int,re.findall('[0-9]+',node.get('bounds')))
  if b-y>35:
   print((x+r)//2,(y+b)//2)
   exit(0)
exit(1)
PY
 then
  read -r tx ty <pt
  adb shell input tap "$tx" "$ty"
  break
 fi
 adb shell input swipe 460 1540 460 840 540
 sleep 1
 adb shell uiautomator dump /sdcard/check.xml
 adb exec-out cat /sdcard/check.xml >check.xml
done
sleep 1
adb exec-out screencap -p >guide.png
adb shell uiautomator dump /sdcard/guide.xml
adb exec-out cat /sdcard/guide.xml >guide.xml
grep -q 'ANT Radio Service' guide.xml
grep -q 'ANT+ Plugins Service' guide.xml
grep -q 'všech 5 oprávnění' guide.xml
echo 'PASS guide shows missing services and five Health Connect permissions'
# Use only the synthetic fixtures in the disposable emulator.
adb shell am force-stop "$pkg"
adb shell -T run-as "$pkg" tee "$dir/guided_session_v1.xml" <guided_session_v1.xml >/dev/null
echo '<map><int name="days" value="3"/><int name="OATS" value="125"/></map>' >dinnerPlanV1.xml
echo '<map><string name="kg">79.5</string></map>' >parmic_weight_target.xml
for name in dinnerPlanV1 parmic_weight_target; do adb shell -T run-as "$pkg" tee "$dir/$name.xml" < "$name.xml" >/dev/null; done
restart() {
 adb shell am start -W -n "$pkg/cz.parma.fit.MainActivity"
 sleep 5
}
open_backup() {
 screen
 touch_label "můj den • plán"
 screen
 touch_label "zálohy"
 screen
}
password() {
 screen
 python3 - "$1" <<'PY' >points
import re,sys,xml.etree.ElementTree as ET
fields=[n for n in ET.parse("day.xml").iter("node") if n.get('class')=='android.widget.EditText']
assert len(fields)==int(sys.argv[1])
for node in fields:
 x,y,r,b=map(int,re.findall('[0-9]+',node.get('bounds')))
 print((x+r)//2,(y+b)//2)
PY
 mapfile -t pts <points
 for pt in "${pts[@]}"; do
  adb shell input tap $pt
  sleep 0.6
  adb shell input text QAonlyEmulator2026
  sleep 0.4
  if adb shell dumpsys input_method |grep -F 'mInputShown=true' >/dev/null; then adb shell input keyevent KEYCODE_BACK; sleep 1; fi
 done
 screen
 touch_label "$2"
 for retry in {1..30}; do
  sleep 2
  screen
  if ! grep -q 'Kontroluji data' day.xml; then break; fi
 done
 adb exec-out screencap -p >afterbackup.png
 adb shell run-as "$pkg" ls -l no_backup
 adb shell dumpsys notification | grep -iE 'ToastRecord.*parma' |tail -2 || true
}
restart
open_backup
touch_label "vytvořit místní zálohu"
password 2 vytvořit
adb exec-out run-as "$pkg" cat no_backup/diary.parmic >original.bin
wc -c original.bin
test "$(wc -c <original.bin)" -gt 75
head -c 8 original.bin | grep PARMIC-1
echo 'PASS encrypted local backup'
adb shell am force-stop "$pkg"
sed 's/331/449/g' parma_fit.xml >changed.xml
adb shell -T run-as "$pkg" tee "$dir/parma_fit.xml" <changed.xml >/dev/null
# Reject a tampered copy and make sure no preference switch was made.
python3 - <<'PY'
b=bytearray(open('original.bin','rb').read())
b[-1]^=1
open('corrupt.bin','wb').write(b)
PY
adb shell -T run-as "$pkg" tee no_backup/diary.parmic <corrupt.bin >/dev/null
restart
restore() {
 open_backup
 touch_label "obnovit místní kopii"
 password 1 ověřit
}
restore
screen
grep -q 'Dnes fyzicky náročný den' day.xml
adb exec-out run-as "$pkg" cat "$dir/parma_fit.xml" |grep 449
test -z "$(adb shell run-as "$pkg" ls "$dir" | grep 'diary_index' || true)"
echo 'PASS damaged copy rejected without switching'
adb shell -T run-as "$pkg" tee no_backup/diary.parmic <original.bin >/dev/null
restore
screen
grep -q 'Potvrď nahrazení dat' day.xml
adb exec-out screencap -p >restore.png
adb exec-out run-as "$pkg" cat "$dir/parma_fit.xml" |grep 449
test -z "$(adb shell run-as "$pkg" ls "$dir" | grep 'diary_index' || true)"
touch_label 'nahradit data'
sleep 6
adb shell am force-stop "$pkg"
restart
read_index() {
 adb exec-out run-as "$pkg" cat "$dir/diary_index.xml" >index.xml
 python3 - <<'PY'
import xml.etree.ElementTree as ET,re
v=ET.parse("index.xml").find(".//string[@name='active']").text
assert re.fullmatch('_[a-f0-9-]{36}',v)
print(v)
PY
}
first=$(read_index)
check_values() {
 for name in parma_fit parmic_manual_weight_kg guided_session_v1 parmic_weight_target dinnerPlanV1; do
  adb exec-out run-as "$pkg" cat "$dir/$name$first.xml" >"$name-restored.xml"
 done
 python3 - <<'PY'
import xml.etree.ElementTree as ET
for name in ['parma_fit','parmic_manual_weight_kg','guided_session_v1','parmic_weight_target','dinnerPlanV1']:
 def read(s):return {x.get('name'):(x.tag,x.get('value'),x.text) for x in ET.parse(name+s+'.xml').getroot()}
 a,b=read(''),read('-restored')
 assert all(b[k]==v for k,v in a.items()),(a,b)
 print('PASS restored content',name)
PY
}
check_values
restore
screen
grep -q 'Dnes fyzicky náročný den' day.xml
test "$first" = "$(read_index)"
check_values
echo 'PASS repeat restore identical data without duplicate records'
