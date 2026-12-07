# Zmeria, kolko slovenskych dopytov preklad SkEnDict (appka) prelozi uplne / ciastocne / vobec.
import sys, os, unicodedata
sys.path.insert(0, os.path.dirname(__file__)); sys.path.insert(0, sys.argv[2])
import queries, clip_ref, clip_tok
m = clip_ref.load_dict(sys.argv[1]); clip_tok.load(sys.argv[3])
def strip(s): return "".join(c for c in unicodedata.normalize("NFD", s.lower()) if unicodedata.category(c) != "Mn")
rows = [(sk, en, "caltech") for sk, en, _ in queries.CALTECH] + [(sk, en, "coco") for sk, en, _ in queries.COCO] \
     + [(sk, en, "fraza") for sk, en, _ in queries.COCO_PHRASES]
stat = {}
out = []
for sk, en, src in rows:
    tr = clip_ref.translate(sk, m)
    words = sk.split(); known = sum(1 for w in words if strip(w) in m) 
    # cele frazy
    full = all(not any(ch.isalpha() and ch not in "abcdefghijklmnopqrstuvwxyz" for ch in t) for t in [tr]) and strip(tr) != strip(sk) or strip(sk) in m
    kind = "plny" if strip(sk) in m or (known == len(words)) else ("ciastocny" if tr.lower() != sk.lower() else "ziadny")
    stat.setdefault(src, {}).setdefault(kind, 0); stat[src][kind] += 1
    ids, pcs = clip_tok.tokenize(tr)
    out.append(f"{src}\t{sk}\t{tr}\t{kind}\t{'|'.join(p.strip() for p in pcs)}\t{en}")
open(os.path.join(os.path.dirname(__file__), "dict_coverage.tsv"), "w").write("sada\tdopyt\tpo_SkEnDict\tpreklad\tCLIP_tokeny\tEN\n" + "\n".join(out) + "\n")
for k, v in stat.items(): print(k, v, "spolu", sum(v.values()))
