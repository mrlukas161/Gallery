"""Doplnok vedúceho: vplyv stropu C pri pravidle T 0,28 / K 12 / F 0,25 (rovnaká metodika ako prah.py)."""
import os, numpy as np
HERE = os.path.dirname(os.path.abspath(__file__))
Q = []
for sada in ("caltech", "coco"):
    z = np.load(os.path.join(HERE, f"skore_{sada}.npz"))
    for k, s, r, f in zip(z["keys"], z["S"], z["R"], z["F"]):
        if k.split("|")[0] == "novy": Q.append((sada, bool(f), s.astype(np.float64), r))
def prep(s, w):
    o = np.argsort(-s); return s[o], w[o], np.cumsum(w[o])
def mass_ge(ss, cw, t):
    i = np.searchsorted(-ss, -t, side="right"); return cw[i - 1] if i > 0 else 0.0
def take(ws, cw, limit): return np.clip(limit - (cw - ws), 0, ws)
def run(T, K, F, C, scale, only=None):
    rec, prec, shown, zero, odpad, sure = [], [], [], [], [], []
    for sada, fr, s, r in Q:
        if only and sada != only: continue
        w = np.where(r, 1.0, float(scale)); ss, ws, cw = prep(s, w); rr = r[np.argsort(-s)]
        nT = mass_ge(ss, cw, T); nF = mass_ge(ss, cw, F); lim = min(C, max(nT, min(K, nF)))
        inc = take(ws, cw, lim); rel = inc[rr].sum()
        rec.append(rel / r.sum()); shown.append(lim); zero.append(rel < 0.5)
        if lim > 0: prec.append(rel / lim)
        s2 = s[~r]; w2 = np.full(len(s2), float(scale)); ss2, ws2, cw2 = prep(s2, w2)
        nT2 = mass_ge(ss2, cw2, T); nF2 = mass_ge(ss2, cw2, F); lim2 = min(C, max(nT2, min(K, nF2)))
        odpad.append(lim2); sure.append(min(nT2, C))
    return (np.mean(rec), np.mean(prec), np.mean(shown), np.percentile(shown, 90), np.mean(zero), np.mean(odpad), np.percentile(odpad, 90), np.mean(sure))
print("pravidlo                 mierka sada     uplnost presnost zobraz  p90   bez  odpad  p90  isty")
for (T, K, F) in ((0.28, 12, 0.25), (0.27, 12, 0.25), (0.28, 0, 0.25)):
    for C in (40, 80, 120, 200, 10**9):
        for scale in (1, 10):
            for only in (None, "caltech", "coco"):
                r = run(T, K, F, C, scale, only)
                print(f"T{T} K{K:<2} F{F} C{C if C<10**9 else 'inf':<4} {scale:>3}x  {only or 'spolu':8} {r[0]:.3f}   {r[1]:.3f}   {r[2]:6.1f} {r[3]:5.0f} {r[4]*100:4.1f}% {r[5]:5.1f} {r[6]:4.0f} {r[7]:5.1f}")
