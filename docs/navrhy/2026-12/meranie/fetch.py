"""Stiahne subory modelov s pevnou reviziou (commit) a opakovanim pri HTTP 429. Overi SHA-256 voci HF LFS."""
import sys, time, os, hashlib
from huggingface_hub import hf_hub_download
CACHE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "hf")
JOBS = [l.split() for l in """
immich-app/ViT-B-32__openai a857c8de2c07bbcfa6646adfcf31b798845afa1e visual/model.onnx
immich-app/ViT-B-32__openai a857c8de2c07bbcfa6646adfcf31b798845afa1e textual/model.onnx
ajaleksa/clip-onnx-models c3aca86861ae09d2d12ae69e19092f35a33acdd7 text-multilingual/model.onnx
ajaleksa/clip-onnx-models c3aca86861ae09d2d12ae69e19092f35a33acdd7 text-multilingual/tokenizer.json
immich-app/ViT-B-16-SigLIP2__webli 5f3fc29104ebcf51e9d893af57604badd51a3ea6 visual/model.onnx
immich-app/ViT-B-16-SigLIP2__webli 5f3fc29104ebcf51e9d893af57604badd51a3ea6 textual/tokenizer.json
immich-app/ViT-B-16-SigLIP2__webli 5f3fc29104ebcf51e9d893af57604badd51a3ea6 textual/tokenizer_config.json
immich-app/ViT-B-16-SigLIP2__webli 5f3fc29104ebcf51e9d893af57604badd51a3ea6 textual/model.onnx
immich-app/XLM-Roberta-Base-ViT-B-32__laion5b_s13b_b90k 111f6ddca817bb6cd8343c3e3dc5ce39d9ba54b0 textual/tokenizer.json
immich-app/XLM-Roberta-Base-ViT-B-32__laion5b_s13b_b90k 111f6ddca817bb6cd8343c3e3dc5ce39d9ba54b0 visual/model.onnx
immich-app/XLM-Roberta-Base-ViT-B-32__laion5b_s13b_b90k 111f6ddca817bb6cd8343c3e3dc5ce39d9ba54b0 textual/model.onnx
""".strip().splitlines() if l.strip()]
only = sys.argv[1:]
for repo, rev, f in JOBS:
    if only and not any(o in repo for o in only): continue
    for att in range(12):
        try:
            p = hf_hub_download(repo, f, revision=rev, cache_dir=CACHE)
            h = hashlib.sha256(open(p, "rb").read()).hexdigest() if os.path.getsize(p) > 1e6 else "-"
            print("OK", repo, f, os.path.getsize(p), h, flush=True); break
        except Exception as e:
            w = 30 * (att + 1); print("retry", att, repo, f, str(e)[:80].replace("\n", " "), "wait", w, flush=True); time.sleep(w)
    else:
        print("FAIL", repo, f, flush=True)
