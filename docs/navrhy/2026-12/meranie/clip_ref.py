"""Referenčná reprodukcia CLIP cesty appky Galéria+ (rel-0.68) mimo telefónu.
Zdroj pravdy: clip/ClipEncoder.kt, clip/ClipTokenizer.kt, clip/SkEnDict.kt, faces/UprightDecoder.kt,
clip/ClipSearch.kt, helpers/SmartSearch.kt. Spúšťaj s python3 -I.
Použitie:
  python3 -I clip_ref.py tok  <assets_clip_dir> <SkEnDict.kt> "dopyt" ...
  python3 -I clip_ref.py img  <obrazok> <visual.onnx>           (vyžaduje onnxruntime, pillow, numpy)
  python3 -I clip_ref.py text <assets_clip_dir> <SkEnDict.kt> <textual.onnx> "dopyt"
"""
import json, re, sys, unicodedata
sys.path.insert(0, __import__("os").path.dirname(__file__))
import clip_tok  # noqa: E402  (BPE ako ClipTokenizer.kt)

MEAN = (0.48145466, 0.4578275, 0.40821073)
STD = (0.26862954, 0.26130258, 0.27577711)
MAX_DECODE = 512   # ClipIndexer.MAX_DECODE
SIZE = 224
MIN_COS = 0.23     # SmartSearch.CLIP_MIN_COS
TOP_N = 40         # SmartSearch.CLIP_TOP_N

def load_dict(kt_path):
    src = open(kt_path, encoding="utf-8").read()
    body = src[src.index("mapOf("):]
    return dict(re.findall(r'"([^"]+)" to "([^"]+)"', body))

def strip(s):
    return "".join(c for c in unicodedata.normalize("NFD", s.lower().strip()) if unicodedata.category(c) != "Mn")

def translate(q, m):                      # SkEnDict.translate
    words = [w for w in re.split(r"\s+", q.strip()) if w]
    if not words: return q
    keys = [strip(w) for w in words]; out = []; i = 0
    while i < len(words):
        hit = False
        for span in range(min(3, len(words) - i), 1, -1):
            tr = m.get(" ".join(keys[i:i + span]))
            if tr: out.append(tr); i += span; hit = True; break
        if hit: continue
        out.append(m.get(keys[i], words[i])); i += 1
    return " ".join(out).strip()

def tokens77(english):                    # ClipEncoder.tokenize
    ids, _ = clip_tok.tokenize(english)
    real = min(len(ids), 77)
    arr = [ids[i] if i < len(ids) else 0 for i in range(77)]
    mask = [1 if i < real else 0 for i in range(77)]
    return arr, mask

def preprocess(path):                     # UprightDecoder.decode(path,512) + ClipEncoder.preprocess
    import numpy as np
    from PIL import Image, ImageOps
    im = Image.open(path)
    w, h = im.size
    s = 1
    while w // s > MAX_DECODE or h // s > MAX_DECODE: s *= 2
    if s > 1:
        im.draft("RGB", (w // s, h // s))  # JPEG: DCT škálovanie ako BitmapFactory.inSampleSize (≈)
        if im.size != (w // s, h // s):
            im = im.convert("RGB").resize((w // s, h // s), Image.BOX)
    im = ImageOps.exif_transpose(im.convert("RGB")) if hasattr(im, "getexif") else im.convert("RGB")
    W, H = im.size
    if W >= H: x, y, c = W // 2 - H // 2, 0, H
    else: x, y, c = 0, H // 2 - W // 2, W
    im = im.crop((x, y, x + c, y + c)).resize((SIZE, SIZE), Image.BILINEAR)
    a = np.asarray(im, dtype=np.float32) / 255.0
    a = (a - np.array(MEAN, np.float32)) / np.array(STD, np.float32)
    return a.transpose(2, 0, 1)[None].astype(np.float32)  # [1,3,224,224] RGB CHW

def l2(v):
    import numpy as np
    return v / max(float(np.linalg.norm(v)), 1e-9)

def run_img(path, onnx):
    import onnxruntime as ort
    s = ort.InferenceSession(onnx, providers=["CPUExecutionProvider"])
    out = s.run(None, {s.get_inputs()[0].name: preprocess(path)})[0][0]
    return l2(out)

def run_text(q, assets, kt, onnx):
    import numpy as np, onnxruntime as ort
    clip_tok.load(assets); en = translate(q, load_dict(kt)); ids, mask = tokens77(en)
    s = ort.InferenceSession(onnx, providers=["CPUExecutionProvider"])
    ins = s.get_inputs()
    feeds = {ins[0].name: np.array([ids], np.int32)}       # IntBuffer -> int32
    if len(ins) > 1: feeds[ins[1].name] = np.array([mask], np.int32)
    return en, l2(s.run(None, feeds)[0][0])

if __name__ == "__main__":
    cmd = sys.argv[1]
    if cmd == "tok":
        clip_tok.load(sys.argv[2]); m = load_dict(sys.argv[3]); print("slovník:", len(m), "kľúčov")
        for q in sys.argv[4:]:
            en = translate(q, m); ids, _ = tokens77(en)
            print(repr(q), "->", repr(en), "->", [i for i in ids if i], clip_tok.tokenize(en)[1])
    elif cmd == "img":
        print(run_img(sys.argv[2], sys.argv[3])[:8])
    elif cmd == "text":
        en, v = run_text(sys.argv[5], sys.argv[2], sys.argv[3], sys.argv[4]); print(en, v[:8])
