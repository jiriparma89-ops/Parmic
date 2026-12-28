from pathlib import Path
import datetime,json,re,sys,time,subprocess as sp,xml.etree.ElementTree as ET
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
 for i in range(12 if scroll else 1):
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
 for i in range(9):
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
shell("settings","put","secure","show_ime_with_hard_keyboard",0)
if mode=="clean":
 assert shell('pm','clear',pkg)=='Success'
shell("am","start","-W","-n",pkg+"/cz.parma.fit.MainActivity")
time.sleep(6)
if mode=="clean":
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
 for key,value in [('kg','95'),('target','85'),('deadline',(datetime.date.fromisoformat(shell('date','+%F'))+datetime.timedelta(days=200)).strftime('%Y%m%d')),('capacity','60'),('age','40'),('cm','180')]:
  enter(key,value)
 tap("Muž")
for key,value in [('allergies','mak'),('intolerances','laktoza'),('avoidFoods','jablko'),('preferFoods','ryze')]:
 tap(key,True)
 shell('input','text',value)
 if 'mInputShown=true' in shell("dumpsys","input_method"):shell("input","keyevent",4)
shot('profile')
tap("Omezení jsem zkontroloval(a)",True)
shot('review')
tap("Uložit profil")
time.sleep(5)
if 'Mírnější tempo redukce' in texts():
 tap('Posunout')
 time.sleep(5)
shot("home")
data=ET.fromstring(adb('exec-out','run-as',pkg,'cat','shared_prefs/parma_fit.xml'))
value=data.find(".//string[@name='profile."+shell("date","+%F")+"']").text
assert value.startswith('4|') and json.loads(value.split('|',16)[16])==['','mak','laktoza','jablko','ryze']
print("PASS profile persisted",flush=True)
tap("Plán na 30 dní",True)
shot('month')
findPart('kcal')
shot('training')
tap('Jídla')
shot('menu')
menu=texts().lower()
Path("menu.txt").write_text(menu)
assert 'alergie' in menu and 'intolerance' in menu and 'stopy alergenu' in menu
recipes=menu.split('navržené časy',1)[1]
for word in ('snídaně','oběd','svačina','večeře','kcal',' g • s ',' g • t ','min z připravených'):
 assert word in recipes,word
for food in ('jogurt','mléko','cottage','chléb','jablko'):
 assert food not in recipes,food
shell('input','swipe',490,1590,490,450,460)
time.sleep(1)
shot('portions')
print("PASS meals, preparation, macros, restrictions",flush=True)
