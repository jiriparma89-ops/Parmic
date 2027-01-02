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

def menu_ready():
    for _ in range(40):
        tree=nodes()
        lines=[n.get("text","") for n in tree]
        assert not any("isn't responding" in x for x in lines),lines
        if not any("Počítám jídelníček" in x for x in lines):
            return
        time.sleep(1)
    raise RuntimeError("Vypršel čas výpočtu")

def find(label, scroll=False, exact=False, attempts=None):
    for i in range(attempts or (32 if scroll else 5)):
        tree=nodes()
        for n in reversed(tree):
            text=n.get('text','').casefold().strip()
            if label.casefold() not in text or (exact and label.casefold()!=text):
                continue
            x,y,r,b=map(int,re.findall('[0-9]+',n.get("bounds")))
            if b-y>=22 and n.get("enabled")=="true":
                return tree, ((x+r)//2,(y+b)//2)
        if scroll and i>=1:
            shell('input','swipe',490,1420,490,1120,730)
        time.sleep(1)
    raise RuntimeError('Not found '+label)

def tap(label,scroll=False):
    _,point=find(label,scroll,exact=True)
    shell('input','tap',*point)
    time.sleep(1)

def open_date(day):
    # ListView recycles its children. Find the row by local date, never by position.
    target = f"{day.day}. {day.month}."
    for _ in range(32):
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
        # Scroll slowly, compare dates across New Year and correct overshoot.
        base=date.fromisoformat(Path('today').read_text().strip())
        order={f"{dt.day}. {dt.month}.":dt for dt in (base+timedelta(days=i) for i in range(31))}
        visible=[dt for key,dt in order.items() if any(" "+key+"  •" in n.get("text","") for n in tree)]
        lo,hi=y+(b-y)//5,b-(b-y)//5
        a,z=(lo,hi) if visible and min(visible)>day else (hi,lo)
        shell('input','swipe',(x+r)//2,a,(x+r)//2,z,670)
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
        assert "Vynechám •" in menu and "Běžný výběr" in menu
        recipes=menu.split("Navržené časy • odhady na porci",1)[1]
        assert not any(food in recipes.casefold() for food in ["jogurt","cottage","žitný chléb","hummusem","cizrnový dip"])
        assert re.search(r'Denní cíl [1-9]\d+ kcal',menu), menu
        _,point=find("Snídaně •",scroll=True)
        shell("input","tap",*point)
        time.sleep(1)
        tree,_=find("Na porci ≈")
        recipe=collect("recipe-"+str(day),tree)
        assert all(word in recipe for word in ("kJ","Bílkoviny","tuky","sacharidy","1. "," g")),recipe
        find("Vyměnit jídlo")
        assert "Vláknina" in recipe
        find("Hodnotit")
        print("PASS calendar detail, goal and recipe",day,flush=True)
        if day==today+timedelta(days=30):
            tap("Vyměnit jídlo")
            menu_ready()
            tree,_=find("Po ostatních jídlech zbývá")
            assert "1 porce •" in collect("alternatives",tree)
            _,point=find("kcal • chybí")
            shell("input","tap",*point)
            time.sleep(1)
            tree,_=find("Po výměně zbývá")
            preview=collect("swap",tree)
            find("Důvod výměny")
            find("Vyměnit v návrhu")
            assert "Dokoupit na celé období" in preview and "kJ" in preview
            tap("Vyměnit v návrhu")
            print("PASS draft substitution with energy and shopping",flush=True)
            tap("Zrušit")
            tap("Plán na 31 dní",scroll=True)
        else:
            tap("Zpět")
            _,lunch=find("Oběd •",scroll=True)
            shell("input","tap",*lunch)
            time.sleep(1)
            tree,_=find("Na porci ≈")
            plate=collect("lunch-"+str(day),tree)
            if "Uvař 2 porce" in plate:
                assert "Celá dávka • 2 ×" in plate and "48 hodin" in plate
                print("PASS double batch and storage",day,flush=True)
            tap("Zpět")
            tree,_=find("Denní odhad cíle",scroll=True)
            macros=collect("balance-"+str(day),tree)
            assert "sacharidy" in macros and "tuky" in macros and "Návrhy celkem" in macros
            print("PASS daily nutrition targets",day,flush=True)
            tap("Zpět")
    tap("Jídla a nákup")
    menu_ready()
    find("Počet dní • 31",scroll=True)
    find("Týdenní rozpočet a ceny",scroll=True)
    tree,_=find("Dokoupit za celé období",scroll=True)
    assert "Kč" in collect("budget",tree)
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
    if code=="timer":
        tap("Začít trénink")
        import json
        def state(name):
            time.sleep(3)
            shot(name)
            xml=adb("exec-out","run-as","cz.parma.fit.preview","cat","shared_prefs/guided_session_v1.xml")
            return json.loads(ET.fromstring(xml).find("./string[@name='running']").text)
        # UIAutomator waits for idle and cannot dump a ticking countdown.
        # Use the verified button position on this Pixel 5 emulator only.
        started=state("running")
        shell("input","keyevent","223")
        time.sleep(12)
        assert "mWakefulness=Asleep" in shell("dumpsys","power") or "mWakefulness=Dozing" in shell("dumpsys","power")
        shell("input","keyevent","224")
        shell("wm","dismiss-keyguard")
        again=state("wake")
        assert again["since"]==started["since"] and again["steps"]==started["steps"]
        print("PASS screen off and wake with unchanged running session",flush=True)
        assert started["since"]>=0 and len(started["steps"])>1
        shell("input","tap",540,925)
        pause=state("paused")
        assert pause["since"]==-1 and pause["saved"]>0
        shell("input","tap",540,925)
        resumed=state("resumed")
        assert resumed["since"]>started["since"] and resumed["saved"]==pause["saved"]
        for key in ["startedAt","day","steps"]:
            assert started[key]==pause[key]==resumed[key]
        print("PASS one-tap start, pause and resume",flush=True)
        return
    assert today==shell('date','+%F')
    tree,_=find("Začít trénink",exact=True,attempts=8)
    collect("home",tree)
    print("PASS enabled start on stored profile",code,flush=True)
    find("Aktivní regenerace")
    if code=="56":
        tap("Plán na 31 dní",scroll=True)
        open_date(date.fromisoformat(today))
        tap("Jídla")
        tree,_=find("Denní cíl")
        menu=collect("before-month-0",tree)
        assert "Denní cíl" in menu,menu
        print("PASS original profile with meals",flush=True)
        return
    def restart():
        shell("am","force-stop","cz.parma.fit.preview")
        shell("am","start","-W","-n","cz.parma.fit.preview/cz.parma.fit.MainActivity")
        time.sleep(8)
    def body(tag):
        tree,_=find("TĚLO A REGENERACE",scroll=True)
        for i in range(5):
            n=next(n for n in tree if n.get("text")=="TĚLO A REGENERACE")
            x,y,r,b=map(int,re.findall('[0-9]+',n.get("bounds")))
            if y<950:break
            shell("input","swipe",490,1620,490,1280,700)
            tree=nodes()
        report=collect(tag,tree)
        assert all(w in report for w in ["Hmotnost","Do cíle","Kroky","Spánek","Sport","Připravenost"]),report
        print("PASS silhouette",tag,flush=True)
    def graph(theme):
        tap("Trénink")
        tree,_=find("TRÉNINKOVÝ OBJEM",scroll=True)
        for i in range(8):
            row=next(n for n in tree if "TRÉNINKOVÝ OBJEM" in n.get("text",""))
            x,y,r,b=map(int,re.findall('[0-9]+',row.get("bounds")))
            if y<600: break
            shell("input","swipe",490,1320,490,1080,750)
            tree=nodes()
        bar=next(n for n in tree if n.get("content-desc","").startswith("Týden 6 "))
        x,y,r,b=map(int,re.findall('[0-9]+',bar.get("bounds")))
        shell("input","tap",(x+r)//2,(y+b)//2)
        time.sleep(1)
        tree,_=find("Kardio 80 min")
        text=collect("volume-"+theme,tree)
        assert "Síla 40 min" in text and "312 min" in text,text
        print("PASS 8 weeks and week 6 detail",theme,flush=True)
    graph("dark")
    restart()
    tap("Světlý režim")
    time.sleep(6)
    find("Tmavý režim")
    graph("light")
    restart()
    body("light")
    tap("Hmotnost",scroll=True)
    tree,_=find("Vážení")
    collect("weight",tree)
    tap("Zavřít")
    tree,point=find("Cviky a historie",scroll=True)
    shell("input","tap",*point)
    tree,_=find("Zaměření cviků")
    collect("focus",tree)
    tap("Zavřít")
    print("PASS weight and exercise detail",flush=True)
    tap("Trénink")
    tap("Knihovna cviků",scroll=True)
    tree,point=find("Rozevření předloktí",scroll=True)
    shell("input","tap",*point)
    time.sleep(1)
    tree,_=find("Zaměření")
    assert "rotátory" in collect("rotators",tree)
    print("PASS exercise map and technique",flush=True)
    restart()
    tap("Plán na 31 dní",scroll=True)
    tap("Jídla a nákup")
    menu_ready()
    find("Jídelníček od dneška",attempts=16)
    tap("Jeden obchod • porovnat týdny",scroll=True)
    tree,_=find("Týdenní košíky")
    assert "1. týden" in collect("compare",tree)
    tap("Plánovat podle obchodu")
    tree,point=find("Tesco ČR • " )
    shell("input","tap",*point)
    time.sleep(1)
    menu_ready()
    tree,_=find("Návrh jídel na celé období",attempts=15)
    assert "Upřednostním Tesco" in collect("selection",tree)
    tap("Použít v návrhu")
    find("Jídelníček od dneška",attempts=16)
    tap("Jeden obchod • porovnat týdny",scroll=True)
    tree,_=find("Týdenní košíky")
    assert "Nejlevnější kompletní nákup" in collect("one",tree)
    print("PASS one supermarket month",flush=True)
    tap("Zavřít")
    tap("Ceny a velikosti balení",scroll=True)
    tree,_=find("Orientační ceny")
    assert "Tesco" in collect("catalog",tree)
    tap("Zavřít")
    shell("input","swipe",490,900,490,1600,450)
    time.sleep(2)
    tap("Týdenní rozpočet a ceny",scroll=True)
    tree,point=find("Bez limitu")
    collect("prices",tree)
    shell("input","tap",*point)
    shell("input","text","900")
    shell("input","keyevent","4")
    time.sleep(1)
    tap("Použít v návrhu")
    menu_ready()
    find("Návrh jídel na celé období",attempts=18)
    tap("Použít v návrhu")
    tree,_=find("Dokoupit za celé období",scroll=True)
    assert "/ 900 Kč" in collect("costs",tree)
    print("PASS weekly budget applied to editable draft",flush=True)
    tap("Najít levnější výměnu",scroll=True)
    time.sleep(3)
    tree=nodes()
    menu_ready()
    detail=collect("savings",nodes())
    assert "Úspora za nákup" in detail or "Levnější výměna nenalezena" in detail,detail

try:
    check()
except Exception:
    shot('failure')
    raise
