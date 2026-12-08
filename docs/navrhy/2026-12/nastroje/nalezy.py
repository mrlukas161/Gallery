#!/usr/bin/env python3
"""Nálezy brány z denníka: python3 nalezy.py <journal.jsonl> [kľúč pohľadu ...].

Vypíše nálezy hľadačov a k nim verdikty overovateľov (ak už sú).
"""
import json
import sys

path = sys.argv[1]
only = set(sys.argv[2:])
started, done = {}, {}
for line in open(path, encoding='utf-8'):
    try:
        o = json.loads(line)
    except Exception:
        continue
    if o.get('type') == 'started':
        started[o.get('agentId')] = o.get('label') or '?'
    elif o.get('type') == 'result':
        done[o.get('agentId')] = o.get('result')
ver = {}
for a, label in started.items():
    if label.startswith('overuje:') and a in done:
        p = label.split(':')
        ver[(p[1], p[2] if len(p) > 2 else '?')] = done[a]
for a, label in started.items():
    if not label.startswith('hľadá:') or a not in done:
        continue
    key = label.split(':', 1)[1]
    if only and key not in only:
        continue
    r = done[a] or {}
    print('=' * 100)
    print('POHĽAD', key, '— nálezov', len(r.get('findings', [])))
    for i, f in enumerate(r.get('findings', []), 1):
        print('-' * 100)
        print('[%d] %s  %s' % (i, f.get('severity'), f.get('title')))
        print('    súbor: %s:%s' % (f.get('file'), f.get('line')))
        print('    scenár:', f.get('scenario'))
        print('    dôkaz:', f.get('evidence'))
        print('    oprava:', f.get('fix'))
        for k in ((key, str(i)), (key, str(i - 1))):
            if k in ver:
                v = ver[k] or {}
                print('    >>> overenie (%s): real=%s sev=%s veľkosť=%s' % (
                    k[1], v.get('real'), v.get('severity'), v.get('fix_size')))
                print('        dôkaz:', v.get('evidence'))
                print('        oprava:', v.get('fix'))
    print('-' * 100)
    print('PREVERENÉ:', json.dumps(r.get('checked'), ensure_ascii=False)[:3000])
    print('NEPREVERENÉ:', json.dumps(r.get('not_checked'), ensure_ascii=False)[:2000])
