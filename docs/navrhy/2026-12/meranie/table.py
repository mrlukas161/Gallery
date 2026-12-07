"""Zlozi results/eval_*.json do tabulky (markdown) -> results/tabulka.md"""
import json, glob, os, numpy as np
HERE = os.path.dirname(os.path.abspath(__file__)); R = os.path.join(HERE, "results")
lines = ["| text / obraz / sada / výrez / dopyt | mAP | R@10 | P@10 | R@50 | frázy mAP | R-prec. malé | R-prec. stredné | R-prec. veľké | nerel. ≥0.23 | ms text |", "|" + "---|" * 11]
for f in sorted(glob.glob(os.path.join(R, "eval_*.json"))):
    e = json.load(open(f))
    for v, d in e["variants"].items():
        rows = [r for r in d["rows"] if not r["phrase"]]; ph = [r for r in d["rows"] if r["phrase"]]
        def m(k): return np.mean([r[k] for r in rows])
        def sz(b):
            # vazene poctom (dopyt, obrazok) parov v kosi
            num = sum(r["RR_size"][b] * r["nbins"][b] for r in rows if "RR_size" in r and r["RR_size"][b] is not None)
            den = sum(r["nbins"][b] for r in rows if "RR_size" in r and r["RR_size"][b] is not None)
            return f"{num/den:.3f}" if den else "–"
        lines.append(f"| {e['txt']} / {e['vis']} / {e['sada']} / {e['crops']} / {v} | {m('AP'):.3f} | {m('R10'):.3f} | {m('P10'):.3f} | {m('R50'):.3f} | "
                     f"{np.mean([r['AP'] for r in ph]) if ph else float('nan'):.3f} | {sz('maly')} | {sz('stredny')} | {sz('velky')} | {m('nrel_ge_023'):.3f} | {d['ms_text']:.0f} |")
open(os.path.join(R, "tabulka.md"), "w").write("\n".join(lines) + "\n"); print("\n".join(lines))
