from pathlib import Path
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

def check():
    today=Path('today').read_text().strip()
    assert today==shell('date','+%F')
    tree,_=find("Začít trénink",exact=True,attempts=8)
    collect("home",tree)
    print("PASS enabled start on stored profile",code,flush=True)
    if code=="41":
        find("spinning 8 min")
        return

    find("Aktivní regenerace")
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
