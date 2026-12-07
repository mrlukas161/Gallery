"""Úloha 2: pravidlo zobrazenia (prah T, doplnenie do K so skóre >= F, strop C; relatívne a z-skóre pravidlá).
Vstup: skore_caltech.npz, skore_coco.npz (eval_slovnik.py; variant 'novy' = text po preklade novým slovníkom).
Pre každú kombináciu: úplnosť, presnosť, priem. zobrazených, podiel dopytov bez jedinej správnej, odpad (dopyt na
predmet, ktorý v knižnici nie je: z knižnice sa vyhodia jeho správne fotky). Mierka 1x = zmerané na ~3000 fotkách;
mierka 10x = ODHAD pre ~30 000 fotiek: každá nesprávna fotka má váhu 10 (rozdelenie nesprávnych skóre sa zachová).
Zobrazí sa vždy horných `limit` (vážene) fotiek, limit = min(C, max(n>=thr, min(K, n>=F)))."""
import os, sys, itertools, numpy as np
HERE = os.path.dirname(os.path.abspath(__file__))
VAR = sys.argv[1] if len(sys.argv) > 1 else "novy"
Q = []  # (sada, S, R)
for sada in ("caltech", "coco"):
    z = np.load(os.path.join(HERE, f"skore_{sada}.npz"))
    for k, s, r, f in zip(z["keys"], z["S"], z["R"], z["F"]):
        if k.split("|")[0] == VAR: Q.append((sada, bool(f), s.astype(np.float64), r))
print("dopytov:", len(Q), "variant:", VAR)

def prep(s, w):
    o = np.argsort(-s); return s[o], w[o], np.cumsum(w[o])
def mass_ge(ss, cw, t):
    i = np.searchsorted(-ss, -t, side="right"); return cw[i - 1] if i > 0 else 0.0
def take(ws, cw, limit):  # vážená časť každej položky v horných `limit`
    return np.clip(limit - (cw - ws), 0, ws)

def run(rule, scale):
    rec, prec, shown, zero, odpad, odpad_menej, rec_menej = [], [], [], [], [], [], []
    for sada, fr, s, r in Q:
        w = np.where(r, 1.0, float(scale))
        ss, ws, cw = prep(s, w); rr = r[np.argsort(-s)]
        lim, n_sure = rule(ss, ws, cw)
        inc = take(ws, cw, lim); relshown = inc[rr].sum()
        rec.append(relshown / r.sum()); shown.append(lim); zero.append(relshown < 0.5)
        if lim > 0: prec.append(relshown / lim)
        # chýbajúci predmet
        s2 = s[~r]; w2 = np.full(len(s2), float(scale)); ss2, ws2, cw2 = prep(s2, w2)
        lim2, n_sure2 = rule(ss2, ws2, cw2); odpad.append(lim2); odpad_menej.append(lim2 - n_sure2)
    return dict(uplnost=np.mean(rec), presnost=np.mean(prec) if prec else float("nan"), zobrazenych=np.mean(shown),
                bez_spravnej=np.mean(zero), odpad=np.mean(odpad), odpad_med=np.median(odpad), odpad_p90=np.percentile(odpad, 90),
                odpad_isty=np.mean(np.array(odpad) - np.array(odpad_menej)))

def absolute(T, K, F, C):
    def f(ss, ws, cw):
        nT = mass_ge(ss, cw, T); nF = mass_ge(ss, cw, F); lim = min(C, max(nT, min(K, nF))); return lim, min(nT, C)
    return f
def relative(D, F0, C):
    def f(ss, ws, cw):
        t = max(ss[0] - D, F0); n = mass_ge(ss, cw, t); lim = min(C, n); return lim, lim
    return f
def zscore(Z, K, F, C, Tabs=-1.0):
    def f(ss, ws, cw):
        m = (ss * ws).sum() / ws.sum(); sd = np.sqrt(((ss - m) ** 2 * ws).sum() / ws.sum())
        t = max(m + Z * sd, Tabs); nT = mass_ge(ss, cw, t); nF = mass_ge(ss, cw, max(F, m + (Z - 1) * sd) if K else 9)
        lim = min(C, max(nT, min(K, nF))); return lim, min(nT, C)
    return f

INF = 10 ** 9
rows = []
for scale in (1, 10):
    for T, K, F, C in itertools.product((0.21, 0.22, 0.23, 0.24, 0.25), (0, 12, 24, 48), (0.19, 0.20, 0.21, 0.22), (40, 100, INF)):
        if K == 0 and F != 0.19: continue
        if F > T: continue
        rows.append(("abs", f"T={T} K={K} F={F} C={C if C < INF else '∞'}", scale, run(absolute(T, K, F, C), scale)))
    for D, F0, C in itertools.product((0.02, 0.03, 0.04, 0.05), (0.0, 0.19, 0.20, 0.21), (40, INF)):
        rows.append(("rel", f"skóre>=max(najlepšie-{D},{F0}) C={C if C < INF else '∞'}", scale, run(relative(D, F0, C), scale)))
    for Z, K, C, Ta in itertools.product((2.5, 3.0, 3.5, 4.0, 4.5, 5.0), (0, 12, 24), (40, INF), (-1.0, 0.20, 0.21, 0.22)):
        rows.append(("z", f"z>={Z} abs>={Ta if Ta > 0 else '-'} K={K}(z>={Z-1},F>=0.19) C={C if C < INF else '∞'}", scale, run(zscore(Z, K, 0.19, C, Ta), scale)))
cols = ["uplnost", "presnost", "zobrazenych", "bez_spravnej", "odpad", "odpad_med", "odpad_p90", "odpad_isty"]
with open(os.path.join(HERE, f"prah_mriezka_{VAR}.tsv"), "w") as f:
    f.write("rodina\tpravidlo\tmierka\t" + "\t".join(cols) + "\n")
    for fam, name, sc, m in rows: f.write(f"{fam}\t{name}\t{sc}x\t" + "\t".join(f"{m[c]:.3f}" for c in cols) + "\n")
print("zapísané", len(rows))
