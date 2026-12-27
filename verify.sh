set -euo pipefail
pkg=cz.parma.fit.preview
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1 || test "$(adb shell getprop ro.boot.qemu | tr -d '\r')" = 1
if [ "$1" = clean ]; then
 adb install dist/Parmic-Preview.apk
 python3 profile.py clean
 exit
fi
old=33
if [ "$1" = legacy ]; then old=31; fi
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
python3 - "$(adb shell date +%F)" "$old" <<'PY2'
import sys,datetime,xml.etree.ElementTree as ET,json
today=datetime.date.fromisoformat(sys.argv[1].strip())
tree=ET.parse("parmic_manual_weight_kg.xml")
for i in range(1,62):
 ET.SubElement(tree.getroot(),'string',name=str(today-datetime.timedelta(days=i))).text="95.0"
tree.write("parmic_manual_weight_kg.xml")
tree=ET.parse("parma_fit.xml")
sh=tree.find(".//string[@name='shifts']")
sh.text=json.dumps({**json.loads(sh.text),**{str(today+datetime.timedelta(days=i)):['N','D','D','R','SD','V','V'][i % 7] for i in range(-1,30)}})
item=tree.find(".//string[@name='foods']")
rows=json.loads(item.text)
item.text=json.dumps(rows+[dict(rows[0],day=str(today-datetime.timedelta(days=i)),kcal=600,meal=slot) for i in range(1,22) for slot in ["Snídaně","Oběd","Svačina","Večeře"]])
ET.SubElement(tree.getroot(),'string',name='profile.'+str(today-datetime.timedelta(days=21))).text='1|95.0|85.0|'+str(today+datetime.timedelta(days=179))+'|40|180|true|1|60|||LOSE|false'
if sys.argv[2]=="31":
 tree.find(".//string[@name='profile."+str(today-datetime.timedelta(days=21))+"']").set('name','profile.'+str(today))
 tree.find(".//string[@name='profile."+str(today)+"']").text="1|95.0|85.0|"+str(today+datetime.timedelta(days=200))+"|40|180|true|1|0||2350|LOSE|false"
tree.write("parma_fit.xml")
PY2
for name in parma_fit parmic_manual_weight_kg guided_session_v1; do adb shell -T run-as "$pkg" tee "$dir/$name.xml" < "$name.xml" >/dev/null; done
for perm in READ_SLEEP READ_STEPS READ_HEART_RATE READ_EXERCISE READ_ACTIVE_CALORIES_BURNED; do adb shell pm grant "$pkg" android.permission.health.$perm || echo "grant unavailable"; done
for code in "$old" 34; do
 if [ "$code" = 34 ]; then adb install -r dist/Parmic-Preview.apk; fi
 adb shell dumpsys package "$pkg" > package$code
 grep "versionCode=$code " package$code
 grep -E 'health.READ_(SLEEP|STEPS|HEART_RATE|EXERCISE|ACTIVE_CALORIES_BURNED): granted=' package$code | sed 's@, flags=.*@@' | sort > permissions$code || true
 cat permissions$code
 test "$(grep -c 'granted=true' permissions$code)" = 5
 adb shell am start -W -n "$pkg/cz.parma.fit.MainActivity"
 sleep 6
 adb logcat -d -s AndroidRuntime:E
 adb shell pidof "$pkg"
 python3 profile.py "$code" "$old"
 adb shell am force-stop "$pkg"
 for name in parma_fit parmic_manual_weight_kg guided_session_v1; do
  adb exec-out run-as "$pkg" cat "$dir/$name.xml" > "$name$code.xml"
 done
done
cmp permissions$old permissions34
python3 - "$old" <<'PY'
import sys,xml.etree.ElementTree as ET
for name in ['parma_fit','parmic_manual_weight_kg','guided_session_v1']:
 def fields(s): return {x.get('name'):x.text for x in ET.parse(name+s+'.xml').getroot()}
 for key,value in fields('').items():
  assert value==fields('34')[key]==fields(sys.argv[1])[key]
  print(key,'PASS')
PY
if [ "$old" = 31 ]; then
 adb shell am start -W -n "$pkg/cz.parma.fit.MainActivity"
 sleep 5
 python3 profile.py auto
fi
# After byte-for-byte field checks, change ONLY the generated shift two days ahead.
# This is a synthetic fixture change, not a calendar editing UI test.
if [ "$old" = 33 ]; then
 python3 - "$(adb shell date +%F)" <<'PY3'
import json,sys,datetime,xml.etree.ElementTree as ET
day=str(datetime.date.fromisoformat(sys.argv[1].strip())+datetime.timedelta(days=2))
prefs=ET.parse("parma_fit34.xml")
field=prefs.find(".//string[@name='shifts']")
shifts=json.loads(field.text)
assert shifts[day]=='D'
shifts[day]='N'
field.text=json.dumps(shifts)
prefs.write("revised.xml",encoding='utf-8')
PY3
 adb shell -T run-as "$pkg" tee "$dir/parma_fit.xml" <revised.xml >/dev/null
 adb shell am start -W -n "$pkg/cz.parma.fit.MainActivity"
 sleep 8
 python3 profile.py revised
fi
