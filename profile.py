from pathlib import Path
from datetime import date, timedelta
import re,sys,time,subprocess as sp,xml.etree.ElementTree as ET

code=sys.argv[1]
def adb(*args):
    return sp.check_output(['adb',*map(str,args)],timeout=25)

def shell(*args):
    return adb("shell",*args).decode().strip()

def shot(name):
    Path(code+'-'+name+'.png').write_bytes(adb('exec-out','screencap','-p'))

def nodes():
    for _ in range(4):
        try:
            path='/sdcard/qa-'+str(time.monotonic_ns())+'.xml'
            shell('uiautomator','dump',path)
            raw=adb('exec-out','cat',path)
            Path('current.xml').write_bytes(raw)
            return list(ET.fromstring(raw).iter("node"))
        except (ET.ParseError,sp.SubprocessError):
            time.sleep(1)
    raise RuntimeError('No valid UI dump')

def collect(name,tree):
    text='\n'.join(n.get('text','') for n in tree)
    Path(code+'-'+name+'.txt').write_text(text)
    shot(name)
    return text

def find(label, scroll=False, exact=False, attempts=None):
    for i in range(attempts or (14 if scroll else 5)):
        tree=nodes()
        for n in reversed(tree):
            text=n.get('text','').casefold().strip()
            if label.casefold() not in text or (exact and label.casefold()!=text):
                continue
            x,y,r,b=map(int,re.findall('[0-9]+',n.get("bounds")))
            if b-y>=22 and n.get("enabled")=="true":
                return tree, ((x+r)//2,(y+b)//2)
        if scroll and i>=1:
            shell('input','swipe',490,1590,490,930,480)
        time.sleep(1)
    raise RuntimeError('Not found '+label)

def tap(label,scroll=False):
    _,point=find(label,scroll,exact=True)
    shell('input','tap',*point)
    time.sleep(1)

def open_date(day):
    # ListView recycles its children. Find the row by local date, never by position.
    target = f"{day.day}. {day.month}."
    for _ in range(18):
        tree = nodes()
        for row in tree:
            label = ' '.join(row.get('text','').split())
            if not re.search(r'(?<!\d)' + re.escape(target) + r'\s+•', label):
                continue
            x,y,r,b = map(int,re.findall('[0-9]+',row.get("bounds")))
            if b-y < 22:
                continue
            collect('calendar-'+str(day),tree)
            shell('input','tap',(x+r)//2,(y+b)//2)
            return
        view = next(n for n in tree if n.get('class')=='android.widget.ListView')
        x,y,r,b = map(int,re.findall('[0-9]+',view.get("bounds")))
        shell('input','swipe',(x+r)//2,b-65,(x+r)//2,y+65,220)
        time.sleep(1)
    raise RuntimeError('No calendar row for '+str(day))

def check_month(today):
    tap("Plán na 31 dní",scroll=True)
    find("31 dní • plán podle směn")
    for day in (today,today+timedelta(days=12),today+timedelta(days=30)):
        open_date(day)
        title = f"{day.day}. {day.month}. {day.year} • "
        tree,_ = find(title+"Pohyb")
        movement=collect('movement-'+str(day),tree)
        if day==today+timedelta(days=30):
            assert '40 min' in movement and '20 min' in movement and 'Zahřátí' in movement, movement
        tap("Jídla")
        tree,_ = find(title+"Jídla")
        menu = collect('meals-'+str(day),tree)
        assert "Neověřené omezení" not in menu
        assert "Vynechám •" in menu and "Ověř složení" in menu
        recipes=menu.split("Navržené časy • odhady na porci",1)[1]
        assert not any(food in recipes.casefold() for food in ["jogurt","cottage","žitný chléb","hummusem","cizrnový dip"])
        assert re.search(r'Denní cíl [1-9]\d+ kcal',menu), menu
        for meal in ["Snídaně","Oběd","Svačina","Večeře"]:
            assert re.search(meal+r' • .+ ≈ [1-9]\d* kcal',menu), menu
        assert menu.count(" g • S ")>=4 and menu.count(" g • T ")>=4, menu
        print("PASS calendar detail, goal and 4 meals with macros",day,flush=True)
        tap("Zpět")
    tap("Jídla a nákup")
    find("Počet dní • 31",scroll=True)
    _,point=find("Nákup na celé období",scroll=True)
    shell("input","tap",*point)
    tree,_=find("Košík platí")
    cart=collect("cart",tree)
    assert re.search(r"• [1-9]\d* g",cart) and "jogurt" not in cart.casefold() and "cottage" not in cart.casefold()
    print("PASS 31 day shopping cart",flush=True)
    tap("Hotovo")
    tap("Zrušit")

def check():
    today=Path('today').read_text().strip()
    assert today==shell('date','+%F')
    tree,_=find("Začít trénink",exact=True,attempts=8)
    collect("home",tree)
    print("PASS enabled start on stored profile",code,flush=True)
    find("Aktivní regenerace")
    if code=="44":
        tap("Plán na 31 dní",scroll=True)
        find("Neověřené omezení")
        for delta in [0,30]:
            open_date(date.fromisoformat(today)+timedelta(days=delta))
            find("• Pohyb")
            tap("Jídla")
            tree,_=find("Neověřené omezení")
            collect("before-month-"+str(delta),tree)
            tap("Zpět")
        print("PASS reproduced missing meals on released APK",flush=True)
        return
    check_month(date.fromisoformat(today))
    tree,_=find("Dnešní pohyb",scroll=True)
    collect("today",tree)
    tap("Statistiky")
    tree,_=find("Přehled pohybu",scroll=True)
    collect("statistics",tree)
    tap("Přehled pohybu")
    tree,_=find("Týden •",scroll=True)
    collect("totals",tree)
    shell("input","keyevent","4")
    time.sleep(1)
    print("PASS daily summary and statistics entry",flush=True)
    tap("Trénink")
    tree,point=find("Historie aktivit",scroll=True,exact=True)
    collect("trainer",tree)
    shell("input","tap",*point)
    time.sleep(1)
    find("Historie aktivit")
    tree,point=find("Hry s dětmi",scroll=True)
    collect("history",tree)
    shell("input","tap",*point)
    time.sleep(1)
    collect("detail",nodes())
    tree,_=find("Vyhodnocení trenéra",scroll=True)
    collect("evaluation",tree)
    assert today==shell('date','+%F')
    print("PASS history and coach evaluation of a pre-upgrade manual activity",flush=True)

try:
    check()
except Exception:
    shot('failure')
    raise
