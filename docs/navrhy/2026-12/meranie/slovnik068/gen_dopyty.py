"""Zostaví dopyty.txt (vstup dump testu) a dopyty_meta.tsv (dopyt, druh, sada, kľúč pôvodného dopytu, en)."""
import os, sys, json, unicodedata
HERE = os.path.dirname(os.path.abspath(__file__)); B = os.path.dirname(HERE); sys.path.insert(0, HERE); sys.path.insert(0, B)
import queries, tvary, slova400
def strip(s): return "".join(c for c in unicodedata.normalize("NFD", s) if unicodedata.category(c) != "Mn")
rows = []  # (dopyt, druh, sada, povodny, en)
for sada, L in (("caltech", queries.CALTECH), ("coco", queries.COCO), ("frazy", queries.COCO_PHRASES)):
    for t in L:
        sk, en = t[0], t[1]
        rows.append((sk, "diakritika", sada, sk, en)); rows.append((strip(sk), "bez_diakritiky", sada, sk, en))
        for f in tvary.TVARY.get(sk, []):
            rows.append((f, "tvar", sada, sk, en)); rows.append((strip(f), "tvar_bez_diakritiky", sada, sk, en))
miss = [k for k in tvary.TVARY if k not in {r[3] for r in rows}]
assert not miss, miss
for cat, w, en in slova400.load(): rows.append((w, "slovo400:" + cat, "-", w, en))
for w in slova400.EXTRA.split(";"): rows.append((w.strip(), "extra", "-", w.strip(), ""))
uniq = list(dict.fromkeys(r[0] for r in rows))
open(os.path.join(HERE, "dopyty.txt"), "w").write("\n".join(uniq) + "\n")
with open(os.path.join(HERE, "dopyty_meta.tsv"), "w") as f:
    for r in rows: f.write("\t".join(r) + "\n")
voc = json.load(open("/home/user/gallery/app/src/main/assets/clip/vocab.json", encoding="utf-8"))
open(os.path.join(HERE, "clip_slova.txt"), "w").write("\n".join(sorted(k[:-4] for k in voc if k.endswith("</w>"))) + "\n")
from collections import Counter; print(Counter(r[1] for r in rows), len(uniq))
