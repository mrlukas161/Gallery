#!/usr/bin/env python3
"""Vytiahne vety do changelogu z journal.jsonl línie: z dopracovania, ak ich má, inak z krokov."""
import json, sys, os
arg = sys.argv[1]
if not os.path.exists(arg):
    arg = os.path.join('<session-dir>/subagents/workflows', arg, 'journal.jsonl')
res = []
for line in open(arg, errors='replace'):
    try: o = json.loads(line)
    except Exception: continue
    if o.get('type') == 'result':
        v = o.get('result', o.get('value'))
        if isinstance(v, str):
            try: v = json.loads(v)
            except Exception: continue
        if isinstance(v, dict): res.append(v)
steps = [v for v in res if 'verdict' not in v]
rev_idx = next((i for i, v in enumerate(res) if 'verdict' in v), None)
after = [v for v in res[rev_idx + 1:] if 'verdict' not in v] if rev_idx is not None else []
before = [v for v in (res[:rev_idx] if rev_idx is not None else res) if 'verdict' not in v]
out = []
for v in before: out += v.get('changelog') or []
if after and any(v.get('changelog') for v in after):
    fx = []
    for v in after: fx += v.get('changelog') or []
    print('## kroky'); [print('-', c) for c in out]
    print('## po dopracovaní'); [print('-', c) for c in fx]
else:
    [print('-', c) for c in out]
