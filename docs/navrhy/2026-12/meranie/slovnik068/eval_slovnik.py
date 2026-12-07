"""Úloha 1.3: mAP/R@10/P@10/R@50 (ako bench2.py) pre starý slovník 0.67 (clip_ref.translate nad SkEnDict 0.67),
nový slovník (preklady.tsv = výstup dump testu z kódu appky), nový + doplnky (preklady_s_doplnkami.tsv) a anglický strop.
Vektory fotiek: results/vec_vitb32_{caltech,coco}_app.npy. Text: models/vitb32/textual/model.onnx, 2 vlákna.
Výstup: eval_rows.json (po dopytoch), skore_<sada>.npz (skóre pre úlohu 2), tabulka_slovnik.md"""
import os, sys, json, numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); B = os.path.dirname(HERE); sys.path.insert(0, B)
import bench2, clip_tok, clip_ref
clip_tok.load("/home/user/gallery/app/src/main/assets/clip")
OLD = clip_ref.load_dict(os.path.join(HERE, "SkEnDict_067.kt"))
S = bench2.sess("vitb32/textual/model.onnx", 2)
cache = {}
def enc(text):
    if text not in cache:
        ids, mask = clip_ref.tokens77(text); ins = S.get_inputs(); feeds = {ins[0].name: np.array([ids], np.int32)}
        if len(ins) > 1: feeds[ins[1].name] = np.array([mask], np.int32)
        v = S.run(None, feeds)[0][0]; cache[text] = v / max(np.linalg.norm(v), 1e-9)
    return cache[text]
def readtr(fn):
    p = os.path.join(HERE, fn)
    if not os.path.exists(p): return None
    d = {}
    for l in open(p, encoding="utf-8"):
        c = l.rstrip("\n").split("\t"); d[c[0]] = (c[1], c[2] if len(c) > 2 else "")
    return d
NEW = readtr("preklady.tsv"); NEW2 = readtr("preklady_s_doplnkami.tsv")
meta_rows = [l.rstrip("\n").split("\t") for l in open(os.path.join(HERE, "dopyty_meta.tsv"), encoding="utf-8")]
def metrics(sc, relset):
    order = np.argsort(-sc); rel = relset[order]; nrel = int(relset.sum())
    return {"AP": bench2.ap(rel), "R10": rel[:10].sum() / min(nrel, 10), "R50": rel[:50].sum() / min(nrel, 50), "P10": rel[:10].mean(),
            "rank1": int(np.nonzero(rel)[0][0]) + 1}
out = []
for sada in ("caltech", "coco"):
    meta = json.load(open(os.path.join(B, "data", sada, "meta.json")))
    V = np.load(os.path.join(B, "results", f"vec_vitb32_{sada}_app.npy"))[:, 0, :]
    qs = {q["sk"]: q for q in meta["queries"]}
    SC = {}  # pre úlohu 2: skóre dopytov (nový slovník, s diakritikou, základný tvar) a en
    for dopyt, druh, s, povodny, en in meta_rows:
        if s != sada and not (sada == "coco" and s == "frazy"): continue
        if povodny not in qs: continue
        q = qs[povodny]; relset = np.zeros(V.shape[0], bool); relset[q["relevant"]] = True
        variants = {"stary_0.67": clip_ref.translate(dopyt, OLD), "en_strop": en}
        if NEW: variants["novy"] = NEW[dopyt][0]
        if NEW2: variants["novy_doplnky"] = NEW2[dopyt][0]
        for vn, text in variants.items():
            sc = V @ enc(text); r = metrics(sc, relset)
            r.update({"sada": sada, "frazy": s == "frazy", "druh": druh, "dopyt": dopyt, "povodny": povodny, "var": vn, "text": text,
                      "neznáme": NEW[dopyt][1] if (NEW and vn == "novy") else ""})
            out.append(r)
            if druh == "diakritika" and vn in ("novy", "en_strop", "novy_doplnky"): SC[(vn, povodny)] = (sc.astype(np.float32), relset, s == "frazy")
    np.savez_compressed(os.path.join(HERE, f"skore_{sada}.npz"), keys=np.array([f"{k[0]}|{k[1]}" for k in SC]),
                        S=np.stack([v[0] for v in SC.values()]), R=np.stack([v[1] for v in SC.values()]), F=np.array([v[2] for v in SC.values()]))
    print(sada, "hotovo", len(cache), flush=True)
json.dump(out, open(os.path.join(HERE, "eval_rows.json"), "w"), ensure_ascii=False)
# tabuľka
L = ["| sada | podoba dopytu | n | starý 0.67 mAP | nový mAP | nový+doplnky mAP | strop EN mAP | starý R@10 | nový R@10 | nový P@10 | nový R@50 | strop R@10 | strop P@10 | strop R@50 |", "|" + "---|" * 14]
for sada, fr in (("caltech", False), ("coco", False), ("coco", True)):
    for druhy, nm in ((("diakritika",), "s diakritikou"), (("bez_diakritiky",), "bez diakritiky"), (("tvar",), "skloňované"), (("tvar_bez_diakritiky",), "skloňované bez diakr.")):
        def g(vn, k):
            v = [r[k] for r in out if r["sada"] == sada and r["frazy"] == fr and r["druh"] in druhy and r["var"] == vn]
            return (f"{np.mean(v):.3f}" if v else "–"), len(v)
        n = g("en_strop", "AP")[1]
        if not n: continue
        L.append(f"| {sada}{' frázy' if fr else ''} | {nm} | {n} | {g('stary_0.67','AP')[0]} | {g('novy','AP')[0]} | {g('novy_doplnky','AP')[0]} | {g('en_strop','AP')[0]} | "
                 f"{g('stary_0.67','R10')[0]} | {g('novy','R10')[0]} | {g('novy','P10')[0]} | {g('novy','R50')[0]} | {g('en_strop','R10')[0]} | {g('en_strop','P10')[0]} | {g('en_strop','R50')[0]} |")
open(os.path.join(HERE, "tabulka_slovnik.md"), "w").write("\n".join(L) + "\n"); print("\n".join(L))
