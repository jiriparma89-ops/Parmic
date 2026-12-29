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
    collect('home',tree)
    tap('Trénink')
    label='Žádné tréninky pro období' if code=='37' else 'PLÁN TRENÉRA'
    tree,_=find(label,scroll=True)
    schedule=collect('schedule',tree)
    if code=='37':
        assert 'Žádné tréninky pro období' in schedule
        print('PASS 0.8.8 empty manual list on stored profile despite active coach proposal',flush=True)
        return
    assert 'Žádné tréninky pro období' not in schedule
    assert 'Žádné tréninky pro období' in Path('37-schedule.txt').read_text()
    print('PASS trainer plan visible after update',flush=True)
    tap('Trénink')
    tap('Proč tento plán?',scroll=True)
    tree,_=find('0.8.9-preview (38)',scroll=True)
    collect('diagnosis',tree)
    tap('Přepočítat')
    time.sleep(5)
    tap('Dnes')
    tree,_=find("Začít trénink",exact=True,attempts=10)
    collect('refreshed',tree)
    assert today==shell('date','+%F')
    tap('Trénink')
    tree,_=find('PLÁN TRENÉRA',scroll=True)
    collect('schedule-after-refresh',tree)
    print('PASS installed version, refresh and enabled start without imported measurements',flush=True)

try:
    check()
except Exception:
    shot('failure')
    raise
