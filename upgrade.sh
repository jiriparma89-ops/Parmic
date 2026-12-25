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
for code in 22 23; do
 if [ "$code" = 23 ]; then adb install -r dist/Parmic-Preview.apk; fi
 adb shell dumpsys package "$pkg" > package$code
 grep "versionCode=$code " package$code
 grep -E 'health.READ_(SLEEP|STEPS|HEART_RATE|EXERCISE|ACTIVE_CALORIES_BURNED): granted=' package$code | sort > permissions$code || true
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
cmp permissions22 permissions23
python3 - <<'PY'
import xml.etree.ElementTree as ET
for name in ['parma_fit','parmic_manual_weight_kg','guided_session_v1']:
 def fields(s): return {x.get('name'):x.text for x in ET.parse(name+s+'.xml').getroot()}
 for key,value in fields('').items():
  assert value==fields('23')[key]==fields('22')[key]
  print(key,'PASS')
PY
