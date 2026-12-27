set -euo pipefail
pkg=cz.parma.fit.preview
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1 || test "$(adb shell getprop ro.boot.qemu | tr -d '\r')" = 1
adb install old.apk
dir=shared_prefs
adb shell run-as "$pkg" mkdir -p "$dir"
cat > parma_fit.xml <<'XML'
<map>
<string name="shifts">{"2026-03-03":"D","2026-03-04":"SD"}</string>
<string name="foods">[{"day":"2026-03-03","time":"08:15","meal":"Snídaně","name":"Test","kcal":332,"protein":12}]</string>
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
sh.text=json.dumps({**json.loads(sh.text),**{str(today+datetime.timedelta(days=i)):('RRVNVVVR'[i] if 0<=i<8 else 'V') for i in range(-1,30)}})
item=tree.find(".//string[@name='foods']")
rows=json.loads(item.text)
item.text=json.dumps(rows+[dict(rows[0],day=str(today-datetime.timedelta(days=i)),kcal=390+i*3) for i in range(1,40)])
ET.SubElement(tree.getroot(),'string',name='profile.'+str(today)).text='1|95.0|85.0|2027-07-15|40|180|true|1|0||2350|LOSE|false'
tree.write("parma_fit.xml")
PY2
for name in parma_fit parmic_manual_weight_kg guided_session_v1; do adb shell -T run-as "$pkg" tee "$dir/$name.xml" < "$name.xml" >/dev/null; done
for perm in READ_SLEEP READ_STEPS READ_HEART_RATE READ_EXERCISE READ_ACTIVE_CALORIES_BURNED; do adb shell pm grant "$pkg" android.permission.health.$perm || echo "grant unavailable"; done
for code in 31 32; do
 if [ "$code" = 32 ]; then adb install -r dist/Parmic-Preview.apk; fi
 adb shell dumpsys package "$pkg" > package$code
 grep "versionCode=$code " package$code
 grep -E 'health.READ_(SLEEP|STEPS|HEART_RATE|EXERCISE|ACTIVE_CALORIES_BURNED): granted=' package$code | sed 's@, flags=.*@@' | sort > permissions$code || true
 cat permissions$code
 test "$(grep -c 'granted=true' permissions$code)" = 5
 adb shell am start -W -n "$pkg/cz.parma.fit.MainActivity"
 sleep 6
 adb logcat -d -s AndroidRuntime:E
 adb shell pidof "$pkg"
 python3 profile.py "$code"
 adb shell am force-stop "$pkg"
 for name in parma_fit parmic_manual_weight_kg guided_session_v1; do
  adb exec-out run-as "$pkg" cat "$dir/$name.xml" > "$name$code.xml"
 done
done
cmp permissions31 permissions32
python3 - <<'PY'
import xml.etree.ElementTree as ET
for name in ['parma_fit','parmic_manual_weight_kg','guided_session_v1']:
 def fields(s): return {x.get('name'):x.text for x in ET.parse(name+s+'.xml').getroot()}
 for key,value in fields('').items():
  assert value==fields('31')[key]==fields("32")[key]
  print(key,'PASS')
PY
adb shell am start -W -n "$pkg/cz.parma.fit.MainActivity"
sleep 5
python3 profile.py auto
