"""Pomocný port SkStemmer + SkEnDictionary.translate (46ff2fd94) do Pythonu – LEN na rýchle iterovanie doplnkov;
zhoda s dump testom sa overuje (python3 -I port068.py overit). Zdroj pravdy je výstup MeranieDumpTest."""
import os, re, sys, unicodedata
HERE = os.path.dirname(os.path.abspath(__file__))
TSV = os.path.join(HERE, "sk_en_46ff2fd94.tsv")  # kópia z commitu 46ff2fd94
ENDINGS = ["iach", "iami", "ovia", "ach", "ami", "eho", "emu", "ych", "ymi", "ich", "imi", "iam", "iou", "iek", "ovi", "och",
           "om", "ou", "ov", "ej", "ym", "im", "mi", "am", "ia", "ie", "iu", "ok", "ii", "a", "e", "i", "o", "u", "y", ""]
FIRST = {"ii": ["ia", "ie"], "iou": ["ia"], "ia": ["ie"]}
EARLY = ["", "a", "o"]; LATE = ["e", "y", "i", "ie", "ia"]; DIM = {"iek", "ok"}; DIMB = ["ka", "ko", "ky"]; MOB = ["e", "o", "ie"]
def cons(c): return c.isalpha() and c not in "aeiouy"
def candidates(word):
    out = [word]
    def add(x):
        if x not in out: out.append(x)
    for e in ENDINGS:
        if not word.endswith(e): continue
        st = word[:len(word) - len(e)]
        if len(st) < 3: continue
        for x in FIRST.get(e, []): add(st + x)
        for x in EARLY: add(st + x)
        if e in DIM:
            for x in DIMB: add(st + x)
        if cons(st[-1]) and cons(st[-2]):
            for x in MOB: add(st[:-1] + x + st[-1])
        for x in LATE: add(st + x)
        if st.endswith("c"): add(st[:-1] + "k")
        if st.endswith("s"): add(st[:-1] + "ch")
    return out
def norm(s): return "".join(c for c in unicodedata.normalize("NFD", s.lower().strip()) if unicodedata.category(c) != "Mn")
STOP = set("a aj ale alebo ani ci i k ku na nad o od po pod pre pred pri s so u v vo z zo za ze do cez bez medzi ako the and or of in on with at to".split())
def parse(lines):
    m = {}
    for l in lines:
        if not l.strip() or l.startswith("#") or "\t" not in l: continue
        k, v = l.split("\t", 1)
        if not k: continue
        k = " ".join(x for x in norm(k).split(" ") if x); v = v.strip()
        if k and v and k not in m: m[k] = v
    return m
class D:
    def __init__(self, m):
        self.m = m; self.pw = {w for k in m if " " in k for w in k.split(" ")}
    def lookup(self, k):
        for c in candidates(k):
            if c in self.m: return self.m[c]
    def phrase(self, keys, i):
        span = min(3, len(keys) - i)
        while span >= 2:
            opts = [[c for c in candidates(keys[j]) if c in self.pw][:3] for j in range(i, i + span)]
            if all(opts):
                combos = [""]
                for o in opts: combos = [(p + " " + x if p else x) for p in combos for x in o]
                for c in combos:
                    if c in self.m: return span, self.m[c]
            span -= 1
    def translate(self, q, eng):
        words = [w for w in re.split(r"[^\w]+|_", q) if w]; keys = [norm(w) for w in words]; out = []; unk = []; i = 0
        while i < len(words):
            p = self.phrase(keys, i)
            if p: out.append(p[1]); i += p[0]; continue
            t = self.lookup(keys[i])
            if t: out.append(t)
            else:
                out.append(words[i]); k = keys[i]
                if not (k in STOP or k.isdigit()) and not (all(ord(c) < 128 for c in words[i]) and k in eng): unk.append(words[i].lower())
            i += 1
        return " ".join(out), list(dict.fromkeys(unk))
def clean(t): return re.sub(" +", " ", re.sub("[^a-z0-9 ]", " ", norm(t)).strip())
def load(extra=()):
    lines = []
    for f in extra:
        if os.path.exists(f): lines += open(f, encoding="utf-8").read().split("\n")
    return D(parse(lines + open(TSV, encoding="utf-8").read().split("\n")))
ENG = set(open(os.path.join(HERE, "clip_slova.txt")).read().split())
if __name__ == "__main__" and sys.argv[1] == "overit":
    d = load(); bad = 0
    for l in open(os.path.join(HERE, "preklady.tsv"), encoding="utf-8"):
        q, t, u = l.rstrip("\n").split("\t")[:3]; tt, uu = d.translate(q, ENG)
        if clean(tt) != t or ",".join(uu) != u: bad += 1; print("ROZDIEL", q, "|", t, "|", clean(tt), "|", u, uu)
    print("rozdielov:", bad)
