#!/usr/bin/env python3
"""Stav behu z denníka: python3 jr.py <journal.jsonl> <meno behu>.

Vypíše riadok za každého hotového hľadača a riadok za každý pohľad,
ktorého všetky nálezy sú už overené. Ostatné označenia vypíše po dokončení.
"""
import json
import sys

path, name = sys.argv[1], sys.argv[2]
started, done = {}, {}
try:
    fh = open(path, encoding='utf-8')
except OSError:
    sys.exit(0)
for line in fh:
    try:
        o = json.loads(line)
    except Exception:
        continue
    t = o.get('type')
    if t == 'started':
        started[o.get('agentId')] = o.get('label') or '?'
    elif t == 'result':
        done[o.get('agentId')] = o.get('result')

finders, verif = {}, {}
for a, label in started.items():
    if a not in done:
        continue
    r = done[a]
    if label.startswith('hľadá:'):
        key = label.split(':', 1)[1]
        n = len(r.get('findings', [])) if isinstance(r, dict) else -1
        finders[key] = n
        print('%s %s hotovo nalezov=%d' % (name, label, n))
    elif label.startswith('overuje:'):
        parts = label.split(':')
        key = parts[1]
        real = bool(r.get('real')) if isinstance(r, dict) else None
        verif.setdefault(key, []).append(real)
    else:
        info = ''
        if isinstance(r, dict):
            if 'findings' in r:
                info = 'nalezov=%d' % len(r['findings'])
            if 'verdict' in r:
                info += ' verdict=%s' % r.get('verdict')
            if 'commit' in r:
                info += ' commit=%s' % str(r.get('commit'))[:10]
        print('%s %s hotovo %s' % (name, label, info))
for key, n in finders.items():
    v = verif.get(key, [])
    if n >= 0 and len(v) >= n:
        print('%s pohlad %s overeny: potvrdene=%d z %d' % (name, key, sum(1 for x in v if x), n))
