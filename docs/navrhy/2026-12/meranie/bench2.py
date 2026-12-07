"""Benchmark (skutocne spustany). python3 -I bench2.py img <vis> <sada> <crops> [threads] | eval <txt> <vis> <sada> <crops>
vis: vitb32 (immich ViT-B-32__openai = co appka realne stiahne), vitb32_q8 (int8 dynamicka kvantizacia toho isteho),
     siglip2, siglip2_q8, xlmrb ; crops: app (stredovy vyrez bilinear ako appka) | native (predspracovanie modelu)
     | full (letterbox) | grid4 (full + 2x2) ; txt: clip (appka) | ml (ajaleksa) | siglip2 | siglip2_q8 | xlmrb"""
import os, sys, json, time, re, string, unicodedata
import numpy as np
from PIL import Image, ImageOps
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
M = os.path.join(HERE, "models"); R = os.path.join(HERE, "results"); os.makedirs(R, exist_ok=True)
CLIP_N = ((0.48145466, 0.4578275, 0.40821073), (0.26862954, 0.26130258, 0.27577711)); SIG_N = ((.5, .5, .5), (.5, .5, .5))
VIS = {"vitb32": ("vitb32/visual/model.onnx", CLIP_N, "shortest"), "vitb32_q8": ("vitb32/visual/model_q8.onnx", CLIP_N, "shortest"),
       "siglip2": ("siglip2/visual/model.onnx", SIG_N, "squash"), "siglip2_q8": ("siglip2/visual/model_q8.onnx", SIG_N, "squash"),
       "siglip2_w4": ("siglip2/visual/model_w4.onnx", SIG_N, "squash"), "siglip2_w8": ("siglip2/visual/model_w8.onnx", SIG_N, "squash"), "siglip2_w4a8": ("siglip2/visual/model_w4a8.onnx", SIG_N, "squash"),
       "xlmrb": ("xlmrb/visual/model.onnx", CLIP_N, "shortest"), "xlmrb_q8": ("xlmrb/visual/model_q8.onnx", CLIP_N, "shortest")}
def sess(path, th):
    import onnxruntime as ort
    so = ort.SessionOptions(); so.intra_op_num_threads = th; so.inter_op_num_threads = 1
    so.add_session_config_entry("session.intra_op.allow_spinning", "0")
    return ort.InferenceSession(os.path.join(M, path), so, providers=["CPUExecutionProvider"])

def decode_like_app(path, max_side=512):        # UprightDecoder: inSampleSize mocnina 2 tak, aby strany <= 512
    im = Image.open(path); w, h = im.size; s = 1
    while w // s > max_side or h // s > max_side: s *= 2
    if s > 1:
        im.draft("RGB", (w // s, h // s))
        if im.size != (w // s, h // s): im = im.convert("RGB").resize((w // s, h // s), Image.BOX)
    return ImageOps.exif_transpose(im.convert("RGB"))

def norm(im, n, size=224, res=Image.BICUBIC):
    a = np.asarray(im.resize((size, size), res), np.float32) / 255.0
    return ((a - np.array(n[0], np.float32)) / np.array(n[1], np.float32)).transpose(2, 0, 1)

def center_sq(im):
    W, H = im.size
    if W >= H: x, y, c = W // 2 - H // 2, 0, H
    else: x, y, c = 0, H // 2 - W // 2, W
    return im.crop((x, y, x + c, y + c))

def views(im, vis, crops):
    _, n, mode = VIS[vis]
    if crops == "app": return [norm(center_sq(im), n, res=Image.BILINEAR)]
    if crops == "native": return [norm(im if mode == "squash" else center_sq(im), n)]
    W, H = im.size; S = max(W, H); fill = tuple(int(255 * m) for m in n[0])
    cv = Image.new("RGB", (S, S), fill); cv.paste(im, ((S - W) // 2, (S - H) // 2)); out = [norm(cv, n)]
    if crops == "full": return out
    if mode == "squash": out = [norm(im, n)]  # SigLIP: celok = squash (nativne)
    side = int(min(W, H) * 0.6)
    for (fx, fy) in ((0, 0), (1, 0), (0, 1), (1, 1)):
        x = int((W - side) * fx); y = int((H - side) * fy); out.append(norm(im.crop((x, y, x + side, y + side)), n))
    return out

def cmd_img(vis, sada, crops, th):
    meta = json.load(open(os.path.join(HERE, "data", sada, "meta.json"))); s = sess(VIS[vis][0], th); nm = s.get_inputs()[0].name
    vecs = []; td = te = 0.0
    for it in meta["images"]:
        t0 = time.perf_counter(); im = decode_like_app(os.path.join(HERE, "data", sada, it["file"])); vv = views(im, vis, crops); t1 = time.perf_counter()
        out = np.stack([s.run(None, {nm: v[None].astype(np.float32)})[0][0] for v in vv]); t2 = time.perf_counter()
        td += t1 - t0; te += t2 - t1; vecs.append(out / np.linalg.norm(out, axis=1, keepdims=True))
    k = max(len(v) for v in vecs); arr = np.stack(vecs).astype(np.float32)
    np.save(os.path.join(R, f"vec_{vis}_{sada}_{crops}.npy"), arr)
    n = len(meta["images"]); info = {"vis": vis, "sada": sada, "crops": crops, "threads": th, "n": n, "views": k,
                                     "ms_decode": 1000 * td / n, "ms_encode_per_img": 1000 * te / n, "dim": int(arr.shape[2])}
    json.dump(info, open(os.path.join(R, f"vec_{vis}_{sada}_{crops}.json"), "w")); print(info)

# ---------------- text ----------------
def strip_diac(s): return "".join(c for c in unicodedata.normalize("NFD", s) if unicodedata.category(c) != "Mn")
class Text:
    def __init__(self, txt, th=4):
        self.txt = txt
        if txt == "clip":
            import clip_tok, clip_ref
            clip_tok.load("/home/user/gallery/app/src/main/assets/clip"); self.ref = clip_ref
            self.d = clip_ref.load_dict("/home/user/gallery/app/src/main/kotlin/org/fossify/gallery/clip/SkEnDict.kt")
            self.s = sess("vitb32/textual/model.onnx", th)
        else:
            from tokenizers import Tokenizer
            sub = {"ml": "ml/text-multilingual", "siglip2": "siglip2/textual", "siglip2_q8": "siglip2/textual", "siglip2_q8mm": "siglip2/textual", "siglip2_q8row": "siglip2/textual", "siglip2_trim": "siglip2/textual", "xlmrb_q8row": "xlmrb/textual", "xlmrb": "xlmrb/textual"}[txt]
            self.tk = Tokenizer.from_file(os.path.join(M, sub, "tokenizer.json"))
            self.s = sess(sub + {"_q8": "/model_q8.onnx", "q8mm": "/model_q8mm.onnx", "8row": "/model_q8row.onnx", "trim": "/model_trim.onnx"}.get(txt[-4:] if txt[-4:] in ("q8mm", "8row", "trim") else txt[-3:], "/model.onnx"), th)
    def enc(self, q, use_dict=False):
        t = self.txt
        if t == "clip":
            if use_dict: q = self.ref.translate(q, self.d)
            ids, _ = self.ref.tokens77(q); feeds = {self.s.get_inputs()[0].name: np.array([ids], np.int32)}
        elif t == "ml":
            ids = self.tk.encode(q).ids[:128]; a = np.array([ids], np.int64)
            feeds = {"input_ids": a, "attention_mask": np.ones_like(a)}
        elif t.startswith("siglip2"):  # open_clip clean=canonicalize: male pismena, bez interpunkcie; <eos>; pad <pad>=0 na 64
            q = re.sub(r"\s+", " ", q.lower().translate(str.maketrans("", "", string.punctuation))).strip()
            ids = self.tk.encode(q).ids[:64]; ids = ids + [self.tk.token_to_id("<pad>")] * (64 - len(ids))
            feeds = {"text": np.array([ids], np.int32)}
        else:  # xlmrb / xlmrb_q8row: <s> ... </s>, pad <pad>=1 na 77
            ids = self.tk.encode(q).ids[:77]; ids = ids + [self.tk.token_to_id("<pad>")] * (77 - len(ids))
            feeds = {"text": np.array([ids], np.int32)}
        v = self.s.run(None, feeds)[0][0]; return v / max(np.linalg.norm(v), 1e-9)

def ap(rel):
    h = np.cumsum(rel); return float((h[rel] / (np.nonzero(rel)[0] + 1)).sum() / max(rel.sum(), 1))

def cmd_eval(txt, vis, sada, crops):
    meta = json.load(open(os.path.join(HERE, "data", sada, "meta.json")))
    V = np.load(os.path.join(R, f"vec_{vis}_{sada}_{crops}.npy"))  # [n, k, d]
    T = Text(txt); N = V.shape[0]
    variants = [("sk", lambda q: (q["sk"], False)), ("sk_bez_diakritiky", lambda q: (strip_diac(q["sk"]), False)),
                ("en", lambda q: (q["en"], False)), ("en_foto", lambda q: ("a photo of a " + q["en"], False))]
    if txt == "clip": variants.insert(0, ("sk_appka_SkEnDict", lambda q: (q["sk"], True)))
    out = {"txt": txt, "vis": vis, "sada": sada, "crops": crops, "variants": {}}
    for vn, fn in variants:
        rows = []; tt = 0.0
        for q in meta["queries"]:
            text, ud = fn(q); t0 = time.perf_counter(); qv = T.enc(text, ud); tt += time.perf_counter() - t0
            sc = (V @ qv).max(axis=1); order = np.argsort(-sc); relset = np.zeros(N, bool); relset[q["relevant"]] = True
            rel = relset[order]; nrel = int(relset.sum())
            r = {"q": q["sk"], "R10": rel[:10].sum() / min(nrel, 10), "R50": rel[:50].sum() / min(nrel, 50), "P10": rel[:10].mean(),
                 "AP": ap(rel), "rank1": int(np.nonzero(rel)[0][0]) + 1, "top1_score": float(sc[order[0]]),
                 "rel_ge_023": float((sc[relset] >= 0.23).mean()), "nrel_ge_023": float((sc[~relset] >= 0.23).mean()),
                 "phrase": bool(q.get("phrase"))}
            if "size_bins" in q:
                top = set(order[:50].tolist()); topk = set(order[:100].tolist())
                r["R100_size"] = {b: (len(topk & set(ix)) / len(ix) if len(ix) else None) for b, ix in q["size_bins"].items()}
                topR = set(order[:nrel].tolist())  # R-precision po kosoch velkosti (kolko z kosa je v top-|relevantnych|)
                r["RR_size"] = {b: (len(topR & set(ix)) / len(ix) if len(ix) else None) for b, ix in q["size_bins"].items()}
                r["nbins"] = {b: len(ix) for b, ix in q["size_bins"].items()}
            rows.append(r)
        out["variants"][vn] = {"rows": rows, "ms_text": 1000 * tt / len(rows)}
        objs = [r for r in rows if not r["phrase"]]
        print(f"{txt}/{vis}/{sada}/{crops}/{vn}: mAP {np.mean([r['AP'] for r in objs]):.3f} R@10 {np.mean([r['R10'] for r in objs]):.3f} "
              f"P@10 {np.mean([r['P10'] for r in objs]):.3f} R@50 {np.mean([r['R50'] for r in objs]):.3f}", flush=True)
    json.dump(out, open(os.path.join(R, f"eval_{txt}_{vis}_{sada}_{crops}.json"), "w"), ensure_ascii=False)

if __name__ == "__main__":
    c = sys.argv[1]
    if c == "img": cmd_img(sys.argv[2], sys.argv[3], sys.argv[4], int(sys.argv[5]) if len(sys.argv) > 5 else 2)
    elif c == "eval": cmd_eval(*sys.argv[2:6])
    else: print(__doc__)
