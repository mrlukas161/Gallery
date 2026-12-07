#!/bin/bash
# Zloží prehľad línií (čo zmenili, čo našla kontrola, čo ostalo neoverené) pre záverečnú bránu.
T="$(cd "$(dirname "$0")" && pwd)"; SP="$(dirname "$T")"; OUT="$SP/merge/prehlad-linii.md"
declare -A WF=( [server]=wf_44dc2a1f-e18 [data]=wf_8e7bc211-d53 [rodina]=wf_7a580fc0-264 [spracovanie]=wf_7dfa0e77-9ad [hladanie]=wf_3da875ab-0bc [sfera-snimanie]=wf_eb5fef83-e70 [sfera-skladac]=wf_d66a7d12-bbe [poistka]=wf_39e2dd88-4f6 [skuska]=wf_c2ef6934-672 [hladanie3]=wf_7b875854-024 [texty]=wf_4ecf6b5f-8e1 [brana1]=wf_b06ec9f3-b83 [brana2]=wf_070f0730-38a [brana3]=wf_1544fe79-e6f [brana4]=wf_144a260d-ae6 )
{
  echo "# Prehľad línií 0.68.0 (pre záverečnú kontrolu)"
  echo
  echo "Každá línia: kroky implementácie → nezávislá kontrola diffu (VERDIKT + nálezy) → dopracovanie nálezov."
  echo "Zadania línií sú v $SP/zadania/<línia>-<krok>.md, nálezy pôvodnej kontroly 0.68 v $SP/zadania/nalezy-*.json."
  for k in server data rodina spracovanie hladanie hladanie3 sfera-snimanie sfera-skladac poistka skuska texty brana1 brana2 brana3 brana4; do
    echo; echo "## Línia $k"
    python3 "$T/lane_result.py" "${WF[$k]}" 2>/dev/null | cut -c1-2600
  done
  for f in "$SP"/merge/dodatok-*.md; do [ -f "$f" ] && { echo; cat "$f"; }; done
} > "$OUT"
wc -c "$OUT"
