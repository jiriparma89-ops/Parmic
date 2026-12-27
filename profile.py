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
def details():
 shot("training")
 plan=texts()
 print(plan, flush=True)
 Path("training.txt").write_text(plan)
 if mode!='clean':
  assert '40 min' in plan and '20 min' in plan and '60 min' in plan
 tap('Jídla')
 shot("meals")
 menu=texts()
 print(menu,flush=True)
 Path("meals.txt").write_text(menu)
 recipes=menu.lower().split('navržené časy',1)[1]
 assert 'snídaně' in recipes and 'oběd' in recipes and ' g' in recipes
 assert 'kcal' in recipes and ' g • s ' in recipes and ' g • t ' in recipes
 if mode in ('clean','auto'):
  assert 'vynechám' in menu.lower()
  assert not any(food in recipes for food in ('jogurt','mléko','cottage'))
 if mode != 'clean':
  assert 'Tréninkový den' in menu
 print("PASS recipes and portions", flush=True)

if mode=='revised':
 tap("Plán na 30 dní",True)
 shot("revisedMonth")
 day=datetime.date.fromisoformat(shell("date","+%F"))+datetime.timedelta(days=2)
 findPart(f'{day.day}. {day.month}.  •  noční')
 shot("revisedRest")
 plan=texts()
 print(plan,flush=True)
 assert 'Odpočinek před noční' in plan and '40 min +' not in plan
 assert '40 min +' in Path("training.txt").read_text()
 tap('Jídla')
 shot("revisedMeals")
 menu=texts()
 print(menu,flush=True)
 Path("revisedMeals.txt").write_text(menu)
 assert '10:00 Snídaně' in menu and 'Tréninkový den' not in menu
 assert '08:00 Snídaně' in Path("meals.txt").read_text()
 print("PASS model D to N, workout removed and breakfast moved")
 sys.exit(0)

if mode in ('31','33','34') and sys.argv[2]=='31':
 shot("home"+mode)
 tap('Plán na 30 dní',True)
 shot("month"+mode)
 s=texts()
 print(s,flush=True)
 assert '2350 kcal' in s
 if mode=='31':
  assert '10 min +' in s and '4 min' in s and '8 min +' in s
  print('PASS 0.8.2 short plan reproduced')
 else:
  findPart('Cíl po ověření')
  shot('goalWorkout')
  assert '60 min' in texts()
  print("PASS conditional target for unconfirmed capacity")
 sys.exit(0)

if mode in ('33','34'):
 time.sleep(3)
 shot('home'+mode)
 s=texts()
 assert '2200 kcal' in s
 if mode=='34':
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
  assert 'Aktivní regenerace' in texts()
  findPart('40 min +')
  details()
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
 for key,value in [('kg','95'),('target','85'),('deadline',(datetime.date.fromisoformat(shell('date','+%F'))+datetime.timedelta(days=200)).strftime('%Y%m%d')),('capacity','60'),('age','40'),('cm','180')]:
  enter(key,value)
 tap("Muž")
else:
 enter("capacity","60")
 assert '2350' in texts()
tap('Automaticky podle cíle',True)
shot('auto')
tap('Vlastní omezení',True)
shell('input','text','laktoza')
if 'mInputShown=true' in shell("dumpsys","input_method"):shell("input","keyevent",4)
tap("Omezení jsem zkontroloval(a)",True)
shot('checked')
tap("Uložit profil")
if mode=="clean":
 assert "Mírnější tempo redukce" in texts()
 shot("alternate")
 tap("Posunout")
 print("PASS accepted slower pace")
time.sleep(5)
shot("goal")
s=texts()
print(s,flush=True)
assert "85" in s and "kcal" in s and '2350 kcal' not in s
tap("Plán na 30 dní",True)
shot("month")
assert '30 dní' in texts()

assert 'Aktivní regenerace' in texts()
findPart('40 min +' if mode=='auto' else 'kcal')
details()
if mode=='clean':
 tap('Zpět')
 tap('Další dny')
 day=datetime.date.fromisoformat(shell("date","+%F"))+datetime.timedelta(days=30)
 for _ in range(6):
  page=texts()
  if 'Výhled od' in page: break
  time.sleep(1)
 shot('nextMonth')
 print(page,flush=True)
 assert 'Výhled od' in page and f'{day.day}. {day.month}.  •' in page and 'kcal' in page
 tap('Zavřít')
 shell('input','swipe',450,600,450,1840,500)
 time.sleep(1)
 tap('Začít trénink',True)
 time.sleep(3)
 shot('started')
 dump=shell('dumpsys','activity','service',pkg+'/cz.parma.fit.TrainingService')
 print(dump,flush=True)
 assert 'interval=' in dump
 data=adb('exec-out','run-as',pkg,'cat','shared_prefs/guided_session_v1.xml')
 session=json.loads(ET.fromstring(data).find(".//string[@name='running']").text)
 duration=sum(step['seconds'] for step in session['steps'])
 assert session['since']>=0 and duration>0 and session['day']==shell('date','+%F')
 print('PASS one-tap launch without watch',duration,session['title'],session['note'])
