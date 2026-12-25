set -eu
adb install app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n cz.parma.fit.uitest/cz.parma.fit.MainActivity
sleep 14
adb logcat -d -s AndroidRuntime:E
mkdir -p shots
for file in card1.png card2.png card3.png card4.png card5.png result.txt; do
 adb exec-out run-as cz.parma.fit.uitest cat files/$file >shots/$file
done
grep PASS shots/result.txt
