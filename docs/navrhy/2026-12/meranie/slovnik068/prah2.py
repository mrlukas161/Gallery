"""Úloha 2b: krivky absolútny prah vs z-skóre vs relatívny (bez stropu, bez doplnenia) – úplnosť/presnosť pri rovnakom odpade.
+ vybrané kombinované pravidlá (z + doplnenie + strop). Mierka 1x zmerané, 10x odhad (váha nesprávnych 10)."""
import os, sys, numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
sys.argv = [sys.argv[0], sys.argv[1] if len(sys.argv) > 1 else "novy"]
import prah as P
INF = 10 ** 9
def show(name, rule):
    for sc in (1, 10):
        m = P.run(rule, sc)
        print(f"{name:58s} {sc:>2}x  úpl {m['uplnost']:.3f} pres {m['presnost']:.3f} zobr {m['zobrazenych']:7.1f} bez_spr {m['bez_spravnej']:.3f} odpad {m['odpad']:7.1f} (med {m['odpad_med']:.0f}, p90 {m['odpad_p90']:.0f}, istých {m['odpad_isty']:.1f})")
if __name__ == "__main__":
    print("== absolútny prah, bez stropu")
    for T in (0.24, 0.25, 0.26, 0.27, 0.28, 0.29, 0.30, 0.31): show(f"abs T={T}", P.absolute(T, 0, 1, INF))
    print("== z-skóre, bez stropu")
    for Z in (3.0, 3.5, 4.0, 4.25, 4.5, 4.75, 5.0, 5.5): show(f"z>={Z}", P.zscore(Z, 0, 1, INF))
    print("== relatívny, bez stropu")
    for D in (0.01, 0.015, 0.02, 0.03): show(f"skóre>=najlepšie-{D}", P.relative(D, 0, INF))
