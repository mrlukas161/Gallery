#!/bin/bash
cd /tmp; B=$(dirname "$0")/bench2.py
for j in "vitb32 caltech app" "vitb32 coco app" "xlmrb caltech native" "xlmrb coco native" "vitb32_q8 caltech app" "vitb32 coco full" "vitb32_q8 coco app" "vitb32 coco grid4" "vitb32 caltech full"; do
  echo "START $j $(date -u +%T)"; python3 -I $B img $j 2 2>&1 | grep -vi warning || echo "FAIL $j"; done; echo "DONE q1"
