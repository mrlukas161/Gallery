#!/usr/bin/env python3
"""Kontrola prekrytí reťazcov knižnice commons v appke (línia „texty").
Použitie: check_overrides.py <repo> [--commons <priečinok s res/values a res/values-sk z AAR>]
Overí: (1) každé prekryté meno v knižnici existuje, (2) formátovacie parametre (%s, %1$d…) sú rovnaké ako
v predvolenom (anglickom) texte knižnice, (3) plurály majú slovenské tvary one/few/other,
(4) vykanie v slovenských textoch appky (values-sk/*.xml a values/strings_*.xml).
Exit 0 = v poriadku, 1 = nálezy (vypíše ich)."""
import re, sys, glob, os
import xml.etree.ElementTree as ET

repo = sys.argv[1]
commons = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'diag', 'texty', 'commons')
if '--commons' in sys.argv:
    commons = sys.argv[sys.argv.index('--commons') + 1]

FMT = re.compile(r'%(?:(\d+)\$)?([sdfx])')
VYKANIE = re.compile(
    r'\b(Ste|ste|[Cc]hcete|[Vv]iete|[Mm]ôžete|[Mm]usíte|[Pp]rosím|[Vv]áš|[Vv]aš[eaiou]\w*|[Vv]ám|[Vv]ás|'
    r'[Zz]voľte|[Vv]yberte|[Zz]adajte|[Pp]oužite|[Ss]kúste|[Uu]istite|[Pp]ovoľte|[Zz]apnite|[Vv]ypnite|'
    r'[Kk]liknite|[Pp]održte|[Pp]ridajte|[Pp]ozrite|[Mm]áte|[Bb]udete|[Nn]emáte|[Ss]tlačte|[Pp]otvrďte|'
    r'[Cc]hoďte|[Nn]ájdete|[Uu]pravte|[Oo]pakujte|[Vv]ložte|[Nn]akreslite|[Zz]opakujte|[Vv]edzte|'
    r'[Nn]ajprv vyhľadajte|[Pp]oužívate|[Dd]ostanete|[Uu]vidíte|[Nn]ebudete|[Ss]kontrolujte|[Oo]tvorte|'
    r'[Zz]atvorte|[Pp]očkajte|[Nn]ainštalujte|[Aa]ktualizujte|[Kk]ontaktujte|[Pp]odporte|[Dd]ajte)\b')

def text(el):
    return ''.join(el.itertext())

def load(path):
    out = {}
    if not os.path.exists(path):
        return out
    for el in ET.parse(path).getroot():
        name = el.get('name')
        if el.tag == 'string':
            out[name] = ('string', text(el))
        elif el.tag == 'plurals':
            out[name] = ('plurals', {i.get('quantity'): text(i) for i in el.findall('item')})
        elif el.tag == 'string-array':
            out[name] = ('array', [text(i) for i in el.findall('item')])
    return out

def fmt(s):
    args = []
    for i, m in enumerate(FMT.finditer(s.replace('%%', ''))):
        args.append((m.group(1) or str(i + 1), m.group(2)))
    return sorted(set(args))

problems = []
lib_def = load(os.path.join(commons, 'res', 'values', 'values.xml'))
lib_sk = load(os.path.join(commons, 'res', 'values-sk', 'values-sk.xml'))
app_def = {}
for p in glob.glob(os.path.join(repo, 'app/src/main/res/values/*.xml')):
    app_def.update(load(p))

sk_files = sorted(glob.glob(os.path.join(repo, 'app/src/main/res/values-sk/*.xml')))
n_over = 0
for p in sk_files:
    for name, (kind, val) in load(p).items():
        base = app_def.get(name) or lib_def.get(name)
        if base is None:
            problems.append(f'{os.path.basename(p)}: „{name}" nemá predvolený text v appke ani v knižnici')
            continue
        if name not in app_def:
            n_over += 1
        if base[0] != kind:
            problems.append(f'{os.path.basename(p)}: „{name}" je {kind}, predvolený text je {base[0]}')
            continue
        if kind == 'string':
            if fmt(val) != fmt(base[1]):
                problems.append(f'{os.path.basename(p)}: „{name}" parametre {fmt(val)} ≠ predvolené {fmt(base[1])}')
        elif kind == 'plurals':
            want = fmt(base[1].get('other', ''))
            for q in ('one', 'few', 'other'):
                if q not in val:
                    problems.append(f'{os.path.basename(p)}: plurál „{name}" nemá tvar {q}')
            for q, s in val.items():
                # tvar „one" smie číslo vynechať (napr. „1 súbor" napísané slovom), ostatné nie
                if fmt(s) != want and not (q == 'one' and not fmt(s)):
                    problems.append(f'{os.path.basename(p)}: plurál „{name}"/{q} parametre {fmt(s)} ≠ {want}')

own = sk_files + sorted(glob.glob(os.path.join(repo, 'app/src/main/res/values/strings_*.xml')))
for p in own:
    for name, (kind, val) in load(p).items():
        vals = [val] if kind == 'string' else (list(val.values()) if kind == 'plurals' else val)
        for s in vals:
            m = VYKANIE.search(s)
            if m:
                problems.append(f'{os.path.basename(p)}: „{name}" vyká („{m.group(0)}"): {s[:90]}')

print(f'prekrytí knižnice v values-sk: {n_over}; slovenských súborov: {len(own)}; nálezov: {len(problems)}')
for x in problems:
    print(' -', x)
sys.exit(1 if problems else 0)
