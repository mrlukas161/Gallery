"""Nahradi tabulku vnoreni (Gather nad text.token_embedding.weight) int8 tabulkou so skalou po riadkoch.
Gather(W) -> Mul(Cast(Gather(Wq)), Gather(scale)). Vstup: model s 4-bit MatMulNBits. Pouzitie: emb_rowq.py in.onnx out.onnx"""
import sys, os, numpy as np, onnx
from onnx import numpy_helper as nh, helper as h
m = onnx.load(sys.argv[1]); g = m.graph
init = {t.name: t for t in g.initializer}
name = sys.argv[3] if len(sys.argv) > 3 else "text.token_embedding.weight"; W = nh.to_array(init[name]).astype(np.float32)
scale = np.maximum(np.abs(W).max(axis=1, keepdims=True), 1e-8) / 127.0
Wq = np.clip(np.round(W / scale), -127, 127).astype(np.int8)
print("max rel. chyba riadku", float((np.abs(Wq * scale - W).max(axis=1) / np.abs(W).max(axis=1)).max()))
g.initializer.remove(init[name])
g.initializer.extend([nh.from_array(Wq, name + "_q"), nh.from_array(scale.astype(np.float32), name + "_s")])
for i, n in enumerate(list(g.node)):
    if n.op_type == "Gather" and n.input[0] == name:
        ids, out = n.input[1], n.output[0]
        new = [h.make_node("Gather", [name + "_q", ids], [out + "_gq"], axis=0),
               h.make_node("Cast", [out + "_gq"], [out + "_gf"], to=onnx.TensorProto.FLOAT),
               h.make_node("Gather", [name + "_s", ids], [out + "_gs"], axis=0),
               h.make_node("Mul", [out + "_gf", out + "_gs"], [out])]
        g.node.remove(n)
        for k, nn in enumerate(new): g.node.insert(i + k, nn)
onnx.save(m, sys.argv[2]); print(os.path.getsize(sys.argv[2]) // 10**6, "MB")
