from pathlib import Path
import datetime,re,sys,time,subprocess as sp,xml.etree.ElementTree as ET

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

def collect(name):
    text='\n'.join(n.get('text','') for n in nodes())
    Path(code+'-'+name+'.txt').write_text(text)
    shot(name)
    return text

def tap(label,scroll=False):
    for i in range(9 if scroll else 3):
        for n in nodes():
            if label.casefold() not in n.get('text','').casefold():
                continue
            x,y,r,b=map(int,re.findall('[0-9]+',n.get("bounds")))
            if b-y<45:
                continue
            shell('input','tap',(x+r)//2,(y+b)//2)
            time.sleep(1)
            return
        if scroll and i>=1:
            shell('input','swipe',490,1590,490,1050,480)
        time.sleep(1)
    raise RuntimeError('Not found '+label)

def check():
    today=datetime.date.fromisoformat(Path('today').read_text())
    assert str(today)==shell('date','+%F')
    day=today+datetime.timedelta(days=1)
    shot('home')
    tap('Týdenní rozbor',True)
    program=collect('program')
    assert 'kcal' in program and 'Týdenní rozbor' in program
    tap('Plán na 30 dní')
    time.sleep(2)
    collect('month')
    tap(f'{day.day}. {day.month}.  •  volno',True)
    plan=collect('training')
    assert f'{day.day}. {day.month}. {day.year}' in plan,plan[:230]
    assert 'Zahřátí' in plan and 'Zklidnění' in plan,plan[:230]
    if code=='36':
        assert '8 min +' in plan and '4 min' in plan and '40 min +' not in plan,plan[:230]
        print('PASS 0.8.7 short session reproduced on free day',day,flush=True)
    else:
        assert '40 min +' in plan and '20 min' in plan and '60 min' in plan,plan[:230]
        assert 'Pauza' in plan and 'série' in plan and 'Přechod' in plan
        assert '8 min +' in Path('36-training.txt').read_text()
        print('PASS 0.8.8 full hour on the same future free day',day,flush=True)
        for i in range(2):
            shell('input','swipe',490,1590,490,450,460)
            time.sleep(1)
            shot('steps'+str(i))
    tap('Jídla')
    menu=collect('menu').lower()
    for word in ('snídaně','oběd','svačina','večeře','kcal',' g • s ',' g • t ','min z připravených'):
        assert word in menu,word
    shell('input','swipe',490,1590,490,450,460)
    time.sleep(1)
    shot('portions')
    print('PASS four meals, preparation, macros',flush=True)

try:
    check()
except Exception:
    shot('failure')
    raise
