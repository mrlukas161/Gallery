"""Cas skutocnych modelov (median 15 behov po 3 zahriatiach) pri 1 a 2 vlaknach + cas vytvorenia sessie. CPU je zdielane s inymi agentmi -> orientacne."""
import os, sys, time, resource, numpy as np, onnxruntime as ort
M = os.path.join(os.path.dirname(os.path.abspath(__file__)), "models")
jobs = [("vitb32 fp32", "vitb32/visual/model.onnx"), ("vitb32 int8 dyn", "vitb32/visual/model_q8.onnx"),
        ("siglip2 fp32", "siglip2/visual/model.onnx"), ("siglip2 w8 (MatMulNBits)", "siglip2/visual/model_w8.onnx"),
        ("siglip2 w4 (MatMulNBits)", "siglip2/visual/model_w4.onnx"), ("siglip2 int8 dyn", "siglip2/visual/model_q8.onnx"),
        ("siglip2 text fp32", "siglip2/textual/model.onnx"), ("siglip2 text w4+emb8", "siglip2/textual/model_q8row.onnx"),
        ("clip text fp32", "vitb32/textual/model.onnx"), ("ml text fp32", "ml/text-multilingual/model.onnx")]
for name, f in jobs:
    for th in (1, 2):
        so = ort.SessionOptions(); so.intra_op_num_threads = th; so.inter_op_num_threads = 1
        so.add_session_config_entry("session.intra_op.allow_spinning", "0")
        t = time.perf_counter(); s = ort.InferenceSession(os.path.join(M, f), so, providers=["CPUExecutionProvider"]); load = time.perf_counter() - t
        i = s.get_inputs()
        if "text" in f or "ml/" in f:
            feeds = {x.name: np.ones([d if isinstance(d, int) else 8 for d in x.shape], np.int64 if "int64" in x.type else np.int32) for x in i}
        else:
            feeds = {i[0].name: np.random.default_rng(0).standard_normal((1, 3, 224, 224)).astype(np.float32)}
        for _ in range(3): s.run(None, feeds)
        ts = []
        for _ in range(15):
            t = time.perf_counter(); s.run(None, feeds); ts.append(time.perf_counter() - t)
        print(f"{name}\t{os.path.getsize(os.path.join(M, f))/1e6:.0f} MB\t{th} vl.\t{np.median(ts)*1000:.1f} ms\tnacitanie {load*1000:.0f} ms", flush=True)
        del s
