#!/bin/bash
set -eo pipefail
source ../android/env.sh; export CP=".:/workspace/Parmic/app/build/tmp/kotlin-classes/debug:$(find /workspace/android/home/caches/modules-2 -name json-20250107.jar):$(find /workspace/android/home/caches/modules-2 -name kotlin-stdlib-2.1.20.jar):$ANDROID_HOME/platforms/android-36/android.jar"
javac -encoding UTF-8 -cp "$CP" Model86.java
java -cp "$CP" Model86
python3 - <<'PY'
import json
s=json.load(open('model86.json'))
steps=s['steps']
assert s['mode']=='BIKE' and s['low']==105 and s['high']==126 and s['since']==-1
assert steps[0]['cardioPhase']=='WARM' and steps[1]['cardioPhase'] in ('TEMPO','STEADY')
first=next(i for i,row in enumerate(steps) if row.get('move'))
assert sum(row['seconds'] for row in steps[:first])==2460
assert sum(row['seconds'] for row in steps)==3600
print('PASS synthetic workout',len(steps),'phases')
PY
