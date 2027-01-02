set -euo pipefail
pkg=cz.parma.fit.preview
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1 || test "$(adb shell getprop ro.boot.qemu | tr -d '\r')" = 1
# Reproduce an afternoon on the emulator for the time-sensitive recovery fixture.
adb shell settings put global auto_time_zone 0
adb shell cmd alarm set-timezone America/New_York
adb shell date
old=56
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
tree=ET.parse("guided_session_v1.xml")
day=str(today-datetime.timedelta(days=5))
ET.SubElement(tree.getroot(),'string',name='completed.'+day).text="WALK:12"
ET.SubElement(tree.getroot(),'string',name='mix.'+day).text="8:4:0"
for age in [9,11,16,19,24,31,38,45,54]:
 d=str(today-datetime.timedelta(days=age))
 for k,v in [('completed.',"BIKE:60"),('mix.',"40:20:0"),("effort.","RIGHT")]:
  ET.SubElement(tree.getroot(),"string",name=k+d).text=v
tree.write("guided_session_v1.xml")
open('today','w').write(str(today))
tree=ET.parse("parmic_manual_weight_kg.xml")
for i in range(1,62):
 ET.SubElement(tree.getroot(),'string',name=str(today-datetime.timedelta(days=i))).text="95.0"
tree.write("parmic_manual_weight_kg.xml")
tree=ET.parse("parma_fit.xml")
ET.SubElement(tree.getroot(),'string',name='grocery.pack.CHICKEN').text='500'
ET.SubElement(tree.getroot(),'string',name='grocery.cost.CHICKEN').text='75'
ET.SubElement(tree.getroot(),'string',name='grocery.pack.TURKEY').text='200'
ET.SubElement(tree.getroot(),'string',name='grocery.cost.TURKEY').text='40'
ET.SubElement(tree.getroot(),'string',name='extraLoad.'+str(today-datetime.timedelta(days=1))).text="FAMILY.moderate"
sh=tree.find(".//string[@name='shifts']")
sh.text=json.dumps({**json.loads(sh.text),**{str(today+datetime.timedelta(days=i)):['V','V','D','R','SD','N','V'][i % 7] for i in range(-1,31)}})
item=tree.find(".//string[@name='foods']")
rows=json.loads(item.text)
item.text=json.dumps(rows+[dict(rows[0],day=str(today-datetime.timedelta(days=i)),kcal=600,meal=slot) for i in range(1,22) for slot in ["Snídaně","Oběd","Svačina","Večeře"]])
ET.SubElement(tree.getroot(),'string',name='profile.'+str(today-datetime.timedelta(days=21))).text='4|95.0|85.0|'+str(today+datetime.timedelta(days=179))+'|40|180|true|1|60|||LOSE|false|RICE|||'+json.dumps(['','apricot, sezam','laktóza','houmous',''])
tree.write("parma_fit.xml")
plan=ET.Element("map")
ET.SubElement(plan,'int',name='CARROT',value='75')
ET.SubElement(plan,"string",name="monthDays").text="31"
ET.ElementTree(plan).write("dinnerPlanV1.xml")
PY2
for name in parma_fit parmic_manual_weight_kg guided_session_v1 dinnerPlanV1; do adb shell -T run-as "$pkg" tee "$dir/$name.xml" < "$name.xml" >/dev/null; done
for perm in READ_SLEEP READ_STEPS READ_HEART_RATE READ_EXERCISE READ_DISTANCE READ_ACTIVE_CALORIES_BURNED; do adb shell pm grant "$pkg" android.permission.health.$perm || echo "grant unavailable"; done
for code in "$old" 57; do
 if [ "$code" = 57 ]; then adb install -r dist/Parmic-Preview.apk; fi
 adb shell dumpsys package "$pkg" > package$code
 grep "versionCode=$code " package$code
 grep -E 'health.READ_(SLEEP|STEPS|HEART_RATE|EXERCISE|DISTANCE|ACTIVE_CALORIES_BURNED): granted=' package$code | sed 's@, flags=.*@@' | sort > permissions$code || true
 cat permissions$code
 test "$(grep -c 'granted=true' permissions$code)" = 6
 adb shell am start -W -n "$pkg/cz.parma.fit.MainActivity"
 sleep 6
 adb logcat -d -s AndroidRuntime:E
 adb shell pidof "$pkg"
 python3 profile.py "$code"
 adb shell am force-stop "$pkg"
 for name in parma_fit parmic_manual_weight_kg guided_session_v1 dinnerPlanV1; do
  adb exec-out run-as "$pkg" cat "$dir/$name.xml" > "$name$code.xml"
 done
done
cmp permissions$old permissions57
python3 - "$old" <<'PY'
import sys,xml.etree.ElementTree as ET
for name in ['parma_fit','parmic_manual_weight_kg','guided_session_v1','dinnerPlanV1']:
 def fields(s): return {x.get('name'):x.text for x in ET.parse(name+s+'.xml').getroot()}
 for key,value in fields('').items():
  assert value==fields('57')[key]==fields(sys.argv[1])[key]
  print(key,'PASS')
PY
