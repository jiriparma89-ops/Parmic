import os,re,sys,time,subprocess as sp,xml.etree.ElementTree as ET
def adb(*args):
 return sp.check_output(['adb',*map(str,args)])
def shell(*args):return adb("shell",*args).decode().strip()
def shot(name):
 open(name+'.png','wb').write(adb("exec-out","screencap","-p"))
def nodes():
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
 for i in range(4 if scroll else 1):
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
clean=sys.argv[1]=='clean'
shell("am","start","-W","-n",pkg+"/cz.parma.fit.MainActivity")
time.sleep(6)
shot('beforeProfile')
tap("Nastavit osobní profil")
shell("settings","put","secure","show_ime_with_hard_keyboard",0)
items=nodes()
def enter(key,value):
 tap(key,items=items)
 shell('input','keyevent','KEYCODE_MOVE_END',*(['KEYCODE_DEL']*9))
 if value:shell('input','text',value)
 if 'mInputShown=true' in shell("dumpsys","input_method"):shell("input","keyevent",4)
for key,value in [('kg','95'),('target','85'),('deadline','20270701'),('capacity','60'),('age','40'),('cm','180')]:
 enter(key,value)
tap("Muž")
shot("profile")
if not clean:
 assert '2110' in [n.get('text') for n in nodes()]
 print('PASS manual target retained')
tap("Vyloučit potraviny",True)
tap("Mléko • jogurt",True)
shot('restrictions')
tap("Použít")
tap("Omezení jsem zkontroloval(a)",True)
shot("confirm")
tap("Uložit profil")
time.sleep(5)
shot("goal")
items=nodes()
texts=' '.join(n.get('text','') for n in items)
print(texts,flush=True)
assert "85" in texts and "kcal" in texts
if not clean:assert "2110" in texts
tap("Plán na 30 dní",True)
shot("month")
items=nodes()
assert any("30 dní" in n.get("text","") for n in items)
shell('input','tap',400,465)
time.sleep(1)
shot('detail')
print('PASS profile and 30-day overview')
