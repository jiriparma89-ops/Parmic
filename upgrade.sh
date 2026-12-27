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
sh=tree.find(".//string[@name='shifts']")
sh.text=json.dumps({**json.loads(sh.text),**{str(today+datetime.timedelta(days=i)):'V' for i in range(-1,30)}})
item=tree.find(".//string[@name='foods']")
rows=json.loads(item.text)
item.text=json.dumps(rows+[dict(rows[0],day=str(today-datetime.timedelta(days=i)),kcal=390+i*3) for i in range(40)])
tree.write("parma_fit.xml")
PY2
for name in parma_fit parmic_manual_weight_kg guided_session_v1; do adb shell -T run-as "$pkg" tee "$dir/$name.xml" < "$name.xml" >/dev/null; done
for perm in READ_SLEEP READ_STEPS READ_HEART_RATE READ_EXERCISE READ_ACTIVE_CALORIES_BURNED; do adb shell pm grant "$pkg" android.permission.health.$perm || echo "grant unavailable"; done
for code in 29 31; do
 if [ "$code" = 31 ]; then adb install -r dist/Parmic-Preview.apk; fi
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
cmp permissions29 permissions31
python3 - <<'PY'
import xml.etree.ElementTree as ET
for name in ['parma_fit','parmic_manual_weight_kg','guided_session_v1']:
 def fields(s): return {x.get('name'):x.text for x in ET.parse(name+s+'.xml').getroot()}
 for key,value in fields('').items():
  assert value==fields('29')[key]==fields("31")[key]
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
button=next((n for n in items if sys.argv[1] in (n.get("text","").lower(),n.get("content-desc","").lower())),None)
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
trap 'adb logcat -d -s AndroidRuntime:E' EXIT
grep -q 'Začít trénink' day.xml
touch_label "terén"
screen
adb exec-out screencap -p >field.png
grep -q 'Zavřít terén' day.xml
touch_label "zavřít terén"
screen
touch_label "kroky"
sleep 3
screen
adb exec-out screencap -p >diagnosis.png
grep -q "synchronizace hodinek" day.xml
adb shell input keyevent KEYCODE_BACK
sleep 1
screen
touch_label "světlý režim"
sleep 4
screen
adb exec-out screencap -p >light.png
grep -qi 'tmavý režim' day.xml
touch_label "tmavý režim"
sleep 4
screen
touch_label "začít trénink"
sleep 2
adb exec-out screencap -p >start.png
adb shell dumpsys activity service "$pkg/cz.parma.fit.TrainingService" | grep 'interval='
echo PASS field, diagnostics, start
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
touch_label "předchozí den"
screen
grep -o 'content-desc="Vybrat datum • [^"]*"' day.xml |head -1 >picked
touch_label "hmotnost • klepnutím vyber den"
screen
adb exec-out screencap -p >graph.png
grep -o 'content-desc="Vybrat datum • [^"]*"' day.xml |head -1 >graphday
if cmp graphday picked; then exit 1; fi
touch_label "90 dní"
screen
adb exec-out screencap -p >long.png
touch_label "7 dní"
screen
touch_label "strava"
screen
adb exec-out screencap -p >food.png
grep -Fq -f graphday day.xml
touch_label "trénink"
screen
grep -Fq -f graphday day.xml
touch_label "zobrazit dnešek"
screen
grep -o 'content-desc="Vybrat datum • [^"]*"' day.xml |head -1 >today
if cmp today graphday; then exit 1; fi
echo PASS shared date and today
adb shell am force-stop "$pkg"
python3 profile.py upgrade
adb shell am force-stop "$pkg"
