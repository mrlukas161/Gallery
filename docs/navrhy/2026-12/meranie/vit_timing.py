"""Meranie CASU (nie kvality!) obrazovych enkoderov s NAHODNYMI vahami na tomto CPU.
Architektura ViT (patch embed, 12 blokov LN/MHA/MLP-GELU, pooling) ako CLIP/SigLIP; cas nezavisi od vah.
fp32 a int8 (dynamicka kvantizacia ORT, MatMul). Vystup: ms/obrazok pri 1, 2 a 4 vlaknach."""
import sys, os, time, numpy as np, onnx
from onnx import helper as h, TensorProto as T, numpy_helper as nh
OUT = sys.argv[1]
def vit(name, img, patch, width=768, layers=12, heads=12, mlp=3072, out_dim=512):
    rng = np.random.default_rng(0); inits = []; nodes = []
    def W(n, shape):
        inits.append(nh.from_array((rng.standard_normal(shape) * 0.02).astype(np.float32), n)); return n
    def C(n, arr): inits.append(nh.from_array(np.array(arr), n)); return n
    g = img // patch; ntok = g * g + 1
    nodes.append(h.make_node("Conv", ["x", W("pw", (width, 3, patch, patch))], ["pe"], strides=[patch, patch]))
    nodes.append(h.make_node("Reshape", ["pe", C("s1", np.array([1, width, g * g], np.int64))], ["pr"]))
    nodes.append(h.make_node("Transpose", ["pr"], ["pt"], perm=[0, 2, 1]))
    nodes.append(h.make_node("Concat", [W("cls", (1, 1, width)), "pt"], ["t0"], axis=1))
    nodes.append(h.make_node("Add", ["t0", W("pos", (1, ntok, width))], ["h0"]))
    cur = "h0"
    hd = width // heads
    for l in range(layers):
        p = f"l{l}_"
        nodes.append(h.make_node("LayerNormalization", [cur, W(p+"g1", (width,)), W(p+"b1", (width,))], [p+"n1"], axis=-1))
        nodes.append(h.make_node("MatMul", [p+"n1", W(p+"qkv", (width, 3 * width))], [p+"qkv_o"]))
        nodes.append(h.make_node("Reshape", [p+"qkv_o", C(p+"s", np.array([1, ntok, 3, heads, hd], np.int64))], [p+"r"]))
        nodes.append(h.make_node("Transpose", [p+"r"], [p+"tr"], perm=[2, 0, 3, 1, 4]))
        nodes.append(h.make_node("Split", [p+"tr"], [p+"q", p+"k", p+"v"], axis=0, num_outputs=3))
        nodes.append(h.make_node("Transpose", [p+"k"], [p+"kt"], perm=[0, 1, 2, 4, 3]))
        nodes.append(h.make_node("MatMul", [p+"q", p+"kt"], [p+"att"]))
        nodes.append(h.make_node("Softmax", [p+"att"], [p+"sm"], axis=-1))
        nodes.append(h.make_node("MatMul", [p+"sm", p+"v"], [p+"av"]))
        nodes.append(h.make_node("Transpose", [p+"av"], [p+"avt"], perm=[0, 1, 3, 2, 4]))
        nodes.append(h.make_node("Reshape", [p+"avt", C(p+"s2", np.array([1, ntok, width], np.int64))], [p+"ao"]))
        nodes.append(h.make_node("MatMul", [p+"ao", W(p+"proj", (width, width))], [p+"po"]))
        nodes.append(h.make_node("Add", [cur, p+"po"], [p+"h1"]))
        nodes.append(h.make_node("LayerNormalization", [p+"h1", W(p+"g2", (width,)), W(p+"b2", (width,))], [p+"n2"], axis=-1))
        nodes.append(h.make_node("MatMul", [p+"n2", W(p+"fc1", (width, mlp))], [p+"f1"]))
        nodes.append(h.make_node("Gelu", [p+"f1"], [p+"ge"], domain="com.microsoft"))
        nodes.append(h.make_node("MatMul", [p+"ge", W(p+"fc2", (mlp, width))], [p+"f2"]))
        nodes.append(h.make_node("Add", [p+"h1", p+"f2"], [p+"h2"])); cur = p+"h2"
    nodes.append(h.make_node("ReduceMean", [cur, C("ax", np.array([1], np.int64))], ["pool"], keepdims=0))
    nodes.append(h.make_node("MatMul", ["pool", W("head", (width, out_dim))], ["emb"]))
    gr = h.make_graph(nodes, name, [h.make_tensor_value_info("x", T.FLOAT, [1, 3, img, img])],
                      [h.make_tensor_value_info("emb", T.FLOAT, [1, out_dim])], inits)
    m = h.make_model(gr, opset_imports=[h.make_opsetid("", 20), h.make_opsetid("com.microsoft", 1)]); m.ir_version = 9
    f = os.path.join(OUT, name + ".onnx"); onnx.save(m, f); return f
import onnxruntime as ort
from onnxruntime.quantization import quantize_dynamic, QuantType
cfgs = [("vitb32_224", 224, 32, 768, 12, 12, 3072, 512), ("vitb16_224", 224, 16, 768, 12, 12, 3072, 768),
        ("vitb16_256", 256, 16, 768, 12, 12, 3072, 768), ("vitb16_384", 384, 16, 768, 12, 12, 3072, 768)]
print("model\tvahy\tMB\tvlakna\tms/obr")
for name, img, p, w, L, hh, mlp, od in cfgs:
    f = vit(name, img, p, w, L, hh, mlp, od); fq = f.replace(".onnx", "_int8.onnx")
    quantize_dynamic(f, fq, weight_type=QuantType.QInt8, extra_options={"DefaultTensorType": onnx.TensorProto.FLOAT})
    x = np.random.default_rng(1).standard_normal((1, 3, img, img)).astype(np.float32)
    for kind, path in (("fp32", f), ("int8", fq)):
        for th in (1, 2, 4):
            so = ort.SessionOptions(); so.intra_op_num_threads = th; so.inter_op_num_threads = 1
            so.add_session_config_entry("session.intra_op.allow_spinning", "0")
            s = ort.InferenceSession(path, so, providers=["CPUExecutionProvider"])
            for _ in range(3): s.run(None, {"x": x})
            ts = []
            for _ in range(10):
                t = time.perf_counter(); s.run(None, {"x": x}); ts.append(time.perf_counter() - t)
            print(f"{name}\t{kind}\t{os.path.getsize(path)/1e6:.0f}\t{th}\t{np.median(ts)*1000:.1f}", flush=True)
