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
if mode in ('31','32'):
 time.sleep(3)
 shot('home'+mode)
 tap('Plán na 30 dní',True)
 shot('month'+mode)
 s=texts()
 print(s,flush=True)
 assert '2482 kcal' in s
 if mode=='31':
  assert 'Pás 10 min' in s and '4 min' in s and 'Pás 8 min' in s
  print('PASS 0.8.2 short plan reproduced')
 else:
  findPart('Cíl po ověření')
  shot('goalWorkout')
  tap('Jídla')
  shot('menu')
  assert 'kcal' in texts() and ' g' in texts()
  print('PASS 0.8.3 goal day and portions')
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
if mode=='auto':
 findPart('60 min')
 shot('hour')
 tap('Jídla')
 shot('portion')
 content=texts().lower()
 print(content,flush=True)
 assert 'vynechám' in content and 'jogurt' in content.split('navržené časy')[0]
 recipes=content.split('navržené časy',1)[1]
 assert 'snídaně' in recipes and 'oběd' in recipes and ' g' in recipes
 assert 'jogurt' not in recipes and 'mléko' not in recipes
 print('PASS excluded ingredient named in notice, absent from recipes')
print('PASS automatic target, restrictions and calendar',mode)
