"""Úloha 2c: kandidátne pravidlá prah + doplnenie „Menej isté" + strop, aj po sadách (predmety=caltech, scény=coco)."""
import os, sys, itertools, numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
var = sys.argv[1] if len(sys.argv) > 1 else "novy"; sys.argv = [sys.argv[0], var]
import prah as P
ALL = list(P.Q)
def show(name, rule):
    for sub, qs in (("všetky", ALL), ("predmety", [q for q in ALL if q[0] == "caltech"]), ("scény", [q for q in ALL if q[0] == "coco"])):
        P.Q[:] = qs
        for sc in (1, 10):
            m = P.run(rule, sc)
            print(f"{name:44s} {sub:8s} {sc:>2}x úpl {m['uplnost']:.3f} pres {m['presnost']:.3f} zobr {m['zobrazenych']:5.1f} bez_spr {m['bez_spravnej']:.3f} odpad {m['odpad']:5.1f} (med {m['odpad_med']:.0f} p90 {m['odpad_p90']:.0f}; z toho isté {m['odpad_isty']:.1f})")
    P.Q[:] = ALL
for T, K, F, C in itertools.product((0.26, 0.27, 0.28), (0, 12, 24), (0.24, 0.25, 0.26), (40,)):
    if K == 0 and F != 0.24: continue
    if F >= T: continue
    show(f"abs T={T} K={K} F={F} C={C}", P.absolute(T, K, F, C))
for Z, K, C in itertools.product((3.5, 4.0, 4.25, 4.5), (0, 12, 24), (40,)):
    show(f"z>={Z} K={K} (doplnok z>={Z-1}) C={C}", P.zscore(Z, K, 0.0, C))
