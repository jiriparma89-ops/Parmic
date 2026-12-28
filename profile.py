from pathlib import Path
import datetime,json,re,sys,time,subprocess as sp,xml.etree.ElementTree as ET
def adb(*args):
 return sp.check_output(['adb',*map(str,args)])
def shell(*args):return adb("shell",*args).decode().strip()
def shot(name):
 open(name+'.png','wb').write(adb("exec-out","screencap","-p"))
def nodes():
 shell("rm","-f","/sdcard/current.xml")
 shell("uiautomator","dump","/sdcard/current.xml")
 data=adb("exec-out","cat","/sdcard/current.xml")
 open("current.xml","wb").write(data)
 return list(ET.fromstring(data).iter("node"))
def find(label,items):
 for n in items:
  if label.lower() in [n.get("text","").lower(),n.get("content-desc","").lower()]:
   a,b,c,d=map(int,re.findall('[0-9]+',n.get("bounds")))
   if d-b>20:return (a+c)//2,(b+d)//2
def tap(label,scroll=False,items=None):
 for i in range(7 if scroll else 1):
  current=nodes() if items is None else items
  p=find(label,current)
  if p:
   print("tap",label,p,flush=True)
   shell("input","tap",*p)
   time.sleep(.65)
   return
  if scroll:shell("input","swipe",490,1630,490,1040,480);time.sleep(.6)
 shot("failure")
 raise RuntimeError([label,[n.get("text") for n in current]])
pkg='cz.parma.fit.preview'
path='shared_prefs/guided_session_v1.xml'
def history():
 return ET.fromstring(adb('exec-out','run-as',pkg,'cat',path))
def running():
 return json.loads(history().find(".//string[@name='running']").text)
def launch():
 shell('am','start','-W','-n',pkg+'/cz.parma.fit.MainActivity')
 time.sleep(6)
def timer():
 dump=shell('dumpsys','activity','service',pkg+'/cz.parma.fit.TrainingService')
 print(dump,flush=True)
 assert 'interval=' in dump
 return int(re.search('interval=(\\d+)',dump)[1])
if sys.argv[1]=='start':
 launch()
 shot("today")
 tap('Začít trénink',True)
 time.sleep(2)
 shot('started')
 assert timer()==0
 s=running()
 assert s['since']>=0 and s['day']==shell('date','+%F')
 print("PASS one tap on actual proposal without watch or sleep",s["title"],s["note"])
 # Pixel 5 portrait. The live timer updates faster than uiautomator's idle wait.
 shell('input','tap',540,910)
 time.sleep(1)
 shot("paused")
 paused=running()
 assert paused['since']==-1 and paused['steps']==s['steps']
 tap('Pokračovat',True)
 time.sleep(2)
 assert timer()==0 and running()['steps']==s['steps']
 sys.exit()
# Restored snapshot produced by the candidate JVM coach with synthetic inputs.
# Only the paused cursor and date change to avoid waiting 41 minutes.
model=json.loads(Path('model88.json').read_text())
steps=model['steps']
assert sum(s['seconds'] for s in steps)==3600
first=next(i for i,s in enumerate(steps) if s.get('move'))
assert sum(s['seconds'] for s in steps[:first])==2460
assert steps[first+1]['title'].startswith('Pauza')
print('Synthetic fixture',model['title'],first,flush=True)
model['day']=shell('date','+%F')
def restore(seconds):
 shell('am','force-stop',pkg)
 model['saved']=1000*seconds
 model['since']=-1
 prefs=history()
 row=prefs.find(".//string[@name='running']")
 if row is None: row=ET.SubElement(prefs,'string',name='running')
 row.text=json.dumps(model,ensure_ascii=False)
 sp.run(['adb','shell','-T','run-as',pkg,'tee',path],input=ET.tostring(prefs,encoding='utf-8'),stdout=sp.DEVNULL,check=True)
 launch()
 tap('PÁS / KOLO',True)
 time.sleep(2)
 overlay=nodes()
 if find("Viewing full screen",overlay) and find("GOT IT",overlay):
  tap("GOT IT",items=overlay)
 time.sleep(1)
 assert running()['steps']==steps
restore(steps[0]['seconds']-7)
shot('warmup')
tap('Pokračovat')
time.sleep(9)
shot('cardio')
assert timer()==1
# Do not read stale XML during the running, animated timer. Inspect screenshots
# and match the service interval to the exact frozen step on disk.
assert running()["steps"][timer()]["title"]==steps[1]["title"]
assert running()['steps']==steps
restore(2460)
shot('move')
tree=nodes()
assert any('Ukázka pohybu' in n.get('content-desc','') for n in tree)
tap('Pokračovat')
time.sleep(2)
assert timer()==first
time.sleep(steps[first]['seconds'])
assert timer()==first+1
assert running()["steps"][timer()]["title"].startswith("Pauza")
shot('rest')
assert running()['steps']==steps
print('PASS paused snapshots, cardio boundary, offline illustration and automatic pause. No physical watch or audio verification.')
