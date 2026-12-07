#!/bin/bash
# Stiahne modely curl-om (pevna revizia), opakuje pri 429, overi SHA-256 z HF API (stlpec 4; "-" = male subory bez LFS).
M=$(dirname "$0")/models
while read -r cfg repo rev f sha; do
  [ -z "$cfg" ] && continue
  out="$M/$cfg/$f"; mkdir -p "$(dirname "$out")"
  for a in 1 2 3 4 5 6 7 8 9 10; do
    if [ -s "$out" ] && { [ "$sha" = "-" ] || [ "$(sha256sum "$out" | cut -d' ' -f1)" = "$sha" ]; }; then echo "OK $cfg $f $(stat -c%s "$out")"; break; fi
    code=$(curl -sS -L -m 1800 -o "$out" -w '%{http_code}' "https://huggingface.co/$repo/resolve/$rev/$f")
    echo "try $a $cfg $f http=$code"; [ "$code" = "200" ] || sleep $((30*a))
  done
done <<'L'
vitb32 immich-app/ViT-B-32__openai a857c8de2c07bbcfa6646adfcf31b798845afa1e visual/model.onnx 33a3df41ceef21acdf371af00f6dd0456ec1f9eba24d03a7720f9c3734e40859
vitb32 immich-app/ViT-B-32__openai a857c8de2c07bbcfa6646adfcf31b798845afa1e textual/model.onnx b80cf0af751533a6712d92247f0ddc0c95208748bc59a1a27f33e67be6864e3b
ml ajaleksa/clip-onnx-models c3aca86861ae09d2d12ae69e19092f35a33acdd7 text-multilingual/model.onnx 5bd22dbfc18be10318d51db3512a700fbbe54a2954eb1385e4a58cbe1bb6f48e
ml ajaleksa/clip-onnx-models c3aca86861ae09d2d12ae69e19092f35a33acdd7 text-multilingual/tokenizer.json -
siglip2 immich-app/ViT-B-16-SigLIP2__webli 5f3fc29104ebcf51e9d893af57604badd51a3ea6 visual/model.onnx fee10c729875dd203d94f396ac3d664e301d39c977ef6d92e7f467a2a716f0b0
siglip2 immich-app/ViT-B-16-SigLIP2__webli 5f3fc29104ebcf51e9d893af57604badd51a3ea6 textual/tokenizer.json 220c63d496e0c14e63eb656c91e0215e926202e4c74b1f089e09f1920d779b04
siglip2 immich-app/ViT-B-16-SigLIP2__webli 5f3fc29104ebcf51e9d893af57604badd51a3ea6 textual/tokenizer_config.json -
siglip2 immich-app/ViT-B-16-SigLIP2__webli 5f3fc29104ebcf51e9d893af57604badd51a3ea6 textual/model.onnx fc9991b415d7d0fac7ed540e875fd08a647c8a1abba99f12542531b004c4b68f
xlmrb immich-app/XLM-Roberta-Base-ViT-B-32__laion5b_s13b_b90k 111f6ddca817bb6cd8343c3e3dc5ce39d9ba54b0 textual/tokenizer.json 3a56def25aa40facc030ea8b0b87f3688e4b3c39eb8b45d5702b3a1300fe2a20
xlmrb immich-app/XLM-Roberta-Base-ViT-B-32__laion5b_s13b_b90k 111f6ddca817bb6cd8343c3e3dc5ce39d9ba54b0 visual/model.onnx 07a431b489757821d9e7460d5e98ecc03aa682f47ffb364b99879e1d6613a54b
xlmrb immich-app/XLM-Roberta-Base-ViT-B-32__laion5b_s13b_b90k 111f6ddca817bb6cd8343c3e3dc5ce39d9ba54b0 textual/model.onnx ca4a815f14666700479ced66ee21cf7ab8878715ba71d144f18bc9571ef152cd
L
