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
mode=sys.argv[1]
def texts():return ' '.join(n.get('text','') for n in nodes())
def findPart(word):
 for i in range(4):
  ns=nodes()
  for n in ns:
   if word in n.get('text',''):
    a,b,c,d=map(int,re.findall('[0-9]+',n.get("bounds")))
    if d-b>40:
     shell('input','tap',(a+c)//2,(b+d)//2)
     time.sleep(1)
     return
  shell('input','swipe',450,1510,450,670,500)
 raise RuntimeError(word)
if mode in ('32','33'):
 time.sleep(3)
 shot('home'+mode)
 s=texts()
 assert '2200 kcal' in s
 if mode=='33':
  findPart('Týdenní rozbor')
  shot('review')
  s=texts()
  print(s,flush=True)
  assert 'nad cílem' in s and '200 kcal/den' in s
  shell("input","swipe",490,1680,490,450,700)
  time.sleep(1)
  shot("cycle")
  tap("Plán na 30 dní")
  shot("calendar")
  assert '30 dní' in texts()
  print('PASS weekly review and month')
 sys.exit(0)
shell("settings","put","secure","show_ime_with_hard_keyboard",0)
if mode=='clean':
 shell("am","start","-W","-n",pkg+"/cz.parma.fit.MainActivity")
 time.sleep(5)
 tap("Nastavit osobní profil")
else:
 tap("Upravit profil")
items=nodes()
def enter(key,value):
 tap(key,items=items)
 shell('input','keyevent','KEYCODE_MOVE_END',*(['KEYCODE_DEL']*9))
 shell('input','text',value)
 if 'mInputShown=true' in shell("dumpsys","input_method"):shell("input","keyevent",4)
if mode=='clean':
 for key,value in [('kg','95'),('target','85'),('deadline','20270701'),('capacity','60'),('age','40'),('cm','180')]:
  enter(key,value)
 tap("Muž")
else:
 enter("capacity","60")
 assert '2482' in texts()
tap('Automaticky podle cíle',True)
shot('auto')
tap('Vlastní omezení',True)
shell('input','text','laktoza')
if 'mInputShown=true' in shell("dumpsys","input_method"):shell("input","keyevent",4)
tap("Omezení jsem zkontroloval(a)",True)
shot('checked')
tap("Uložit profil")
time.sleep(5)
shot("goal")
s=texts()
print(s,flush=True)
assert "85" in s and "kcal" in s and '2482 kcal' not in s
tap("Plán na 30 dní",True)
shot("month")
assert '30 dní' in texts()
