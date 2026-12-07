"""Pokus: tvary s úvodnou predložkou („s mikroskopom" -> „with microscope"): AP s predložkou vs bez nej (len dopyty začínajúce predložkou)."""
import os, sys, json, numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); B = os.path.dirname(HERE); sys.path.insert(0, B)
import bench2, clip_tok, clip_ref
clip_tok.load("/home/user/gallery/app/src/main/assets/clip"); S = bench2.sess("vitb32/textual/model.onnx", 2)
def enc(t):
    ids, _ = clip_ref.tokens77(t); v = S.run(None, {S.get_inputs()[0].name: np.array([ids], np.int32)})[0][0]; return v / np.linalg.norm(v)
PREP = {"with", "on", "in", "near", "under", "behind", "at", "in front of"}
R = json.load(open(os.path.join(HERE, "eval_rows.json"))); res = []
for sada in ("caltech", "coco"):
    meta = json.load(open(os.path.join(B, "data", sada, "meta.json"))); qs = {q["sk"]: q for q in meta["queries"]}
    V = np.load(os.path.join(B, "results", f"vec_vitb32_{sada}_app.npy"))[:, 0, :]
    for r in R:
        if r["sada"] != sada or r["var"] != "novy" or r["druh"] != "tvar" or r["frazy"]: continue
        w = r["text"].split(" ", 1)
        if len(w) < 2 or w[0] not in PREP: continue
        rel = np.zeros(V.shape[0], bool); rel[qs[r["povodny"]]["relevant"]] = True
        sc = V @ enc(w[1]); o = np.argsort(-sc); res.append((r["AP"], bench2.ap(rel[o]), r["dopyt"], r["text"], w[1]))
print("dopytov s úvodnou predložkou:", len(res), "mAP s predložkou %.3f bez %.3f" % (np.mean([x[0] for x in res]), np.mean([x[1] for x in res])))
print("lepšie bez:", sum(x[1] > x[0] + 0.01 for x in res), "horšie bez:", sum(x[1] < x[0] - 0.01 for x in res))
