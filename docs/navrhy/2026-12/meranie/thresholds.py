"""Kalibracia prahu: pre text/obraz/sadu spocita pre absolutne prahy kosinusu priemernu presnost a uplnost mnoziny 'skore >= prah'."""
import sys, os, json, numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE); import bench2
txt, vis, sada, crops, var = sys.argv[1:6]
meta = json.load(open(os.path.join(HERE, "data", sada, "meta.json"))); V = np.load(os.path.join(HERE, "results", f"vec_{vis}_{sada}_{crops}.npy"))
T = bench2.Text(txt); S = []; REL = []
for q in meta["queries"]:
    if q.get("phrase"): continue
    s = (V @ T.enc(q["sk"] if var.startswith("sk") else q["en"], var == "sk_dict")).max(1); r = np.zeros(len(s), bool); r[q["relevant"]] = True; S.append(s); REL.append(r)
S = np.array(S); REL = np.array(REL)
print(f"{txt}/{vis}/{sada}/{var}: relevantne skore p10/p50/p90 = {np.percentile(S[REL],[10,50,90]).round(3)}, nerelevantne p50/p99/p99.9 = {np.percentile(S[~REL],[50,99,99.9]).round(3)}")
for t in np.arange(np.percentile(S[~REL], 90), S.max(), (S.max() - np.percentile(S[~REL], 90)) / 10):
    sel = S >= t; prec = [(sel[i] & REL[i]).sum() / max(sel[i].sum(), 1) for i in range(len(S))]; rec = [(sel[i] & REL[i]).sum() / REL[i].sum() for i in range(len(S))]
    print(f"  prah {t:.3f}: presnost {np.mean(prec):.2f}  uplnost {np.mean(rec):.2f}  priem. vysledkov {sel.sum(1).mean():.1f}")
