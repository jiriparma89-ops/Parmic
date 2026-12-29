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

def check_trainer():
    manual="Uložit plán na vybraný den"
    labels=("Další aktivity","Kalendář tréninků","Rozšířené možnosti")
    seen=set()
    last=None
    for i in range(20):
        tree=nodes()
        viewport=[(n.get("text",""),n.get("bounds","")) for n in tree]
        text="\n".join(label for label,_ in viewport).casefold()
        for hidden in (manual,"Volitelný vlastní plán","Délka tréninku (min)"):
            assert hidden.casefold() not in text, "Manual form visible before expansion"
        for j,label in enumerate(labels):
            if label not in seen and any(label.casefold() in n.get("text","").casefold() and
                    n.get("enabled")=="true" for n in tree):
                seen.add(label)
                collect('trainer-'+str(j),tree)
        if viewport == last:
            break
        last=viewport
        shell("input","swipe",490,1590,490,930,480)
        time.sleep(0.5)
    assert seen==set(labels), "Missing trainer controls "+str(set(labels)-seen)
    tap('Trénink')
    _,point=find("Rozšířené možnosti",scroll=True)
    shell("input","tap",*point)
    time.sleep(1)
    tree,_=find(manual,scroll=True)
    collect("expanded",tree)
    print("PASS activity control, calendar and manual plan visible only after expansion",flush=True)

def check():
    today=Path('today').read_text().strip()
    assert today==shell('date','+%F')
    tree,_=find("Začít trénink",exact=True,attempts=8)
    collect('home',tree)
    tap('Trénink')
    tap('Proč tento plán?',scroll=True)
    label={'39':'0.8.10-preview (39)', '40':'0.8.11-preview (40)'}[code]
    tree,_=find(label,scroll=True)
    diagnosis=collect('diagnosis',tree)
    if code=='39':
        assert 'Posledních 24 h' in diagnosis
        print('PASS 0.8.10 diagnosis and enabled start on stored profile',flush=True)
        return
    assert '0.8.10-preview (39)' in Path('39-diagnosis.txt').read_text()
    assert 'Posledních 24 h' in diagnosis
    print('PASS 24h sleep diagnosis on existing profile without measurements',flush=True)
    tap('Přepočítat')
    time.sleep(5)
    tap('Dnes')
    tree,_=find("Začít trénink",exact=True,attempts=10)
    collect('refreshed',tree)
    assert today==shell('date','+%F')
    tap('Trénink')
    check_trainer()
    tap("Trénink")
    tap("Další aktivity",scroll=True)
    tree,_=find("Hry s dětmi")
    collect("activities",tree)
    shell("input","keyevent","4")
    time.sleep(1)
    tap("Strava")
    tree,_=find("DNEŠNÍ JÍDLA",scroll=True)
    collect("meals",tree)
    print("PASS activity choices and daily meal card",flush=True)
    print('PASS installed version, refresh and enabled start without imported measurements',flush=True)

try:
    check()
except Exception:
    shot('failure')
    raise
