#!/usr/bin/env python3
"""Vypíše výsledky agentov jednej línie z journal.jsonl workflowu.
Použitie: lane_result.py <wf_id | cesta k journal.jsonl> [--full]"""
import json, sys, os, glob
arg = sys.argv[1]
full = '--full' in sys.argv
if not os.path.exists(arg):
    base = '/root/.claude/projects/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/subagents/workflows'
    arg = os.path.join(base, arg, 'journal.jsonl')
W = 100000 if full else 700
def cut(x, n=W):
    s = x if isinstance(x, str) else json.dumps(x, ensure_ascii=False)
    return s if len(s) <= n else s[:n] + ' …'
res = []
for line in open(arg, errors='replace'):
    try: o = json.loads(line)
    except Exception: continue
    if o.get('type') == 'result': res.append(o)
print(f'# {arg}: {len(res)} výsledkov')
for k, o in enumerate(res, 1):
    v = o.get('result', o.get('value'))
    if isinstance(v, str):
        try: v = json.loads(v)
        except Exception: pass
    label = o.get('label') or o.get('agentLabel') or o.get('key') or ''
    print(f'\n===== výsledok {k} {label} =====')
    if not isinstance(v, dict):
        print(cut(v, 3000)); continue
    if 'verdict' in v:
        print('VERDIKT:', v.get('verdict'))
        for f in v.get('findings', []):
            print(f"  * [{f.get('severity')}] {f.get('title')}")
            print(f"      {f.get('file')}:{f.get('line')}")
            for kk in ('scenario', 'fix', 'evidence', 'confidence'):
                if f.get(kk): print(f'      {kk}: {cut(f[kk])}')
        if v.get('assignment_gaps'): print('  MEDZERY:', cut(v['assignment_gaps'], 2500 if not full else W))
        if v.get('summary'): print('  zhrnutie:', cut(v['summary'], 1500))
        continue
    print('vetva', v.get('branch'), 'commit', (v.get('commit') or '')[:10], 'pushed', v.get('pushed'))
    for d in v.get('done', []):
        print('  +', cut(d.get('item') if isinstance(d, dict) else d, 200))
        if full and isinstance(d, dict): print('      ', cut(d.get('what')), '| testy:', cut(d.get('tests')))
    if v.get('not_done'): print('  NEDOKONČENÉ:', cut(v['not_done'], 3000))
    for x in v.get('verification', []): print('  v', cut(x, 330))
    if v.get('not_verified'): print('  NEOVERENÉ:', cut(v['not_verified'], 2500))
    if v.get('risks'): print('  RIZIKÁ:', cut(v['risks'], 2500))
    if v.get('changelog'): print('  CHANGELOG:', cut(v['changelog'], 3000))
    if v.get('summary'): print('  zhrnutie:', cut(v['summary'], 1500))
