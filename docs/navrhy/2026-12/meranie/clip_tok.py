# Verna kópia ClipEncoder.tokenize + ClipTokenizer (BPE) + SkEnDict nie je tu (len tokenizácia)
import json, re, sys
vocab = {}
ranks = {}
def load(A):
    vocab.clear(); ranks.clear()
    vocab.update({k.replace("</w>", " "): v for k, v in json.load(open(A + "/vocab.json", encoding="utf-8")).items()})
    lines = open(A + "/merges.txt", encoding="utf-8").read().split("\n")
    for i, s in enumerate(lines[1:]):
        l = s.split(" ")
        if len(l) >= 2:
            ranks[(l[0], l[1].replace("</w>", " "))] = i
def bytes_to_unicode():
    bs = list(range(ord("!"), ord("~")+1))+list(range(ord("¡"), ord("¬")+1))+list(range(ord("®"), ord("ÿ")+1))
    cs = bs[:]; n = 0
    for b in range(256):
        if b not in bs: bs.append(b); cs.append(256+n); n += 1
    return dict(zip(bs, map(chr, cs)))
BE = bytes_to_unicode()
def pairs(w): return {(w[i], w[i+1]) for i in range(len(w)-1)}
def bpe(tok):
    if len(tok) <= 1: return [tok + " "]
    w = list(tok); w[-1] = w[-1] + " "
    p = pairs(w)
    while True:
        if not any(x in ranks for x in p): break
        first, second = min(p, key=lambda x: ranks.get(x, 1 << 62))
        i = 0; nw = []
        while i < len(w):
            try: j = w.index(first, i)
            except ValueError: nw.extend(w[i:]); break
            nw.extend(w[i:j]); i = j
            if w[i] == first and i < len(w)-1 and w[i+1] == second: nw.append(first+second); i += 2
            else: nw.append(w[i]); i += 1
        w = nw
        if len(w) == 1: break
        p = pairs(w)
    return w
RX = re.compile(r"<\|startoftext\|>|<\|endoftext\|>|'s|'t|'re|'ve|'m|'ll|'d|[^\W\d_]+|\d|[^\s\w]+")
def tokenize(q):
    clean = re.sub(" +", " ", re.sub("[^a-z0-9 ]", " ", q.lower()).strip())
    toks = [49406]; pieces = []
    for m in RX.findall(clean):
        t = "".join(BE[c] for c in m.encode("utf-8"))
        for b in bpe(t): toks.append(vocab[b]); pieces.append(b)
    toks.append(49407)
    return toks, pieces
if __name__ == "__main__":
    load(sys.argv[1])
    print("vocab", len(vocab), "merges", len(ranks), "max id", max(vocab.values()))
    for q in sys.argv[2:]:
        ids, pcs = tokenize(q); print(repr(q), ids, pcs)
