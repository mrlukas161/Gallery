"""Zoznam dopytov testovacích sád, kde nový preklad zlyhal alebo je horší než anglický strop (AP rozdiel > 0.01) -> horsie.tsv"""
import json, os, collections
HERE = os.path.dirname(os.path.abspath(__file__))
R = json.load(open(os.path.join(HERE, "eval_rows.json")))
by = collections.defaultdict(dict)
for r in R: by[(r["sada"], r["dopyt"], r["druh"], r["povodny"])][r["var"]] = r
out = []
for k, v in by.items():
    n, e = v["novy"], v["en_strop"]; d = v.get("novy_doplnky")
    if n["AP"] < e["AP"] - 0.01 or n["neznáme"]:
        out.append((n["AP"] - e["AP"], k, n["text"], e["text"], n["AP"], e["AP"], d["text"] if d else "", d["AP"] if d else float("nan"), n["neznáme"]))
out.sort()
with open(os.path.join(HERE, "horsie.tsv"), "w") as f:
    f.write("rozdiel_AP\tsada\tdruh\tdopyt\ttext_novy\tAP_novy\ttext_en\tAP_en\ttext_s_doplnkami\tAP_s_doplnkami\tnezname\n")
    for o in out:
        f.write(f"{o[0]:+.3f}\t{o[1][0]}\t{o[1][2]}\t{o[1][1]}\t{o[2]}\t{o[4]:.3f}\t{o[3]}\t{o[5]:.3f}\t{o[6]}\t{o[7]:.3f}\t{o[8]}\n")
print(len(out)); print(open(os.path.join(HERE, "horsie.tsv")).read())
# aj lepšie ako strop
better = sorted(((v["novy"]["AP"] - v["en_strop"]["AP"], k[1], v["novy"]["text"], v["en_strop"]["text"]) for k, v in by.items() if v["novy"]["AP"] > v["en_strop"]["AP"] + 0.01), reverse=True)
print("lepšie než strop:", len(better)); [print(b) for b in better[:15]]
