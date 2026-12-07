"""Pripravi data/caltech (Caltech-256 test split, ilee0022/Caltech-256 @6adfe4d) a data/coco (COCO val2017,
LibreYOLO/coco-val2017 @e0158b7, prvych N obrazkov podla mena) + meta.json s dopytmi a relevantnymi indexmi."""
import os, sys, json, io, zipfile
import pyarrow.parquet as pq
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
import queries
RAW = os.path.join(HERE, "data", "raw")
COCO_NAMES = ["person","bicycle","car","motorcycle","airplane","bus","train","truck","boat","traffic light","fire hydrant","stop sign","parking meter","bench","bird","cat","dog","horse","sheep","cow","elephant","bear","zebra","giraffe","backpack","umbrella","handbag","tie","suitcase","frisbee","skis","snowboard","sports ball","kite","baseball bat","baseball glove","skateboard","surfboard","tennis racket","bottle","wine glass","cup","fork","knife","spoon","bowl","banana","apple","sandwich","orange","broccoli","carrot","hot dog","pizza","donut","cake","chair","couch","potted plant","bed","dining table","toilet","tv","laptop","mouse","remote","keyboard","cell phone","microwave","oven","toaster","sink","refrigerator","book","clock","vase","scissors","teddy bear","hair drier","toothbrush"]

def caltech():
    out = os.path.join(HERE, "data", "caltech"); os.makedirs(out, exist_ok=True)
    t = pq.read_table(os.path.join(RAW, "caltech_test.parquet")).to_pylist()
    imgs = []; bycls = {}
    for i, r in enumerate(t):
        f = f"{i:05d}.jpg"; p = os.path.join(out, f)
        if not os.path.exists(p):
            im = Image.open(io.BytesIO(r["image"]["bytes"])).convert("RGB"); im.save(p, quality=92)
        name = r["text"].split(".", 1)[-1] if "." in r["text"] else r["text"]
        imgs.append({"file": f, "cls": name}); bycls.setdefault(name, []).append(i)
    qs = []
    for sk, en, cls in queries.CALTECH:
        if cls not in bycls: print("chyba trieda", cls); continue
        qs.append({"sk": sk, "en": en, "relevant": bycls[cls]})
    json.dump({"images": imgs, "queries": qs, "source": "ilee0022/Caltech-256 test @6adfe4dc6f57ba230aa1c23365dc1e1747b87295"},
              open(os.path.join(out, "meta.json"), "w"), ensure_ascii=False)
    print("caltech", len(imgs), "obrazkov,", len(bycls), "tried,", len(qs), "dopytov; priemer relevantnych",
          sum(len(q["relevant"]) for q in qs) / len(qs))

def coco(n):
    out = os.path.join(HERE, "data", "coco"); os.makedirs(out, exist_ok=True)
    z = zipfile.ZipFile(os.path.join(RAW, "coco-val2017.zip"))
    names = sorted(x for x in z.namelist() if x.endswith(".jpg"))[:n]
    lab = {os.path.basename(x)[:-4]: x for x in z.namelist() if x.endswith(".txt")}
    imgs = []; cat_imgs = {}; cat_size = {}
    for i, zn in enumerate(names):
        f = os.path.basename(zn); p = os.path.join(out, f)
        if not os.path.exists(p): open(p, "wb").write(z.read(zn))
        W, H = Image.open(p).size
        objs = []
        if f[:-4] in lab:
            for line in z.read(lab[f[:-4]]).decode().split("\n"):
                s = line.split()
                if len(s) >= 5:
                    c = int(s[0]); area = float(s[3]) * W * float(s[4]) * H; objs.append((c, area))
        imgs.append({"file": f, "W": W, "H": H})
        for c, a in objs:
            nm = COCO_NAMES[c]; cat_imgs.setdefault(nm, set()).add(i)
            cat_size[(nm, i)] = max(cat_size.get((nm, i), 0), a)  # najvacsi vyskyt kategorie na obrazku
    def size_bin(a): return "maly" if a < 32 * 32 else ("stredny" if a < 96 * 96 else "velky")
    qs = []
    for sk, en, cat in queries.COCO:
        rel = sorted(cat_imgs.get(cat, []))
        if len(rel) < 5: continue
        bins = {"maly": [], "stredny": [], "velky": []}
        for i in rel: bins[size_bin(cat_size[(cat, i)])].append(i)
        qs.append({"sk": sk, "en": en, "relevant": rel, "size_bins": bins})
    for sk, en, cats in queries.COCO_PHRASES:
        rel = sorted(set.intersection(*[cat_imgs.get(c, set()) for c in cats]))
        if len(rel) >= 3: qs.append({"sk": sk, "en": en, "relevant": rel, "phrase": True})
    json.dump({"images": imgs, "queries": qs, "source": "LibreYOLO/coco-val2017 @e0158b748ea2ad94d16a124169d2816b26ac3951 (YOLO ramceky, plocha = ramcek)"},
              open(os.path.join(out, "meta.json"), "w"), ensure_ascii=False)
    tot = {b: sum(len(q["size_bins"][b]) for q in qs if "size_bins" in q) for b in ("maly", "stredny", "velky")}
    print("coco", len(imgs), "obrazkov,", len(qs), "dopytov; par (dopyt,obrazok) podla velkosti", tot)

if __name__ == "__main__":
    caltech(); coco(int(sys.argv[1]) if len(sys.argv) > 1 else 3000)
