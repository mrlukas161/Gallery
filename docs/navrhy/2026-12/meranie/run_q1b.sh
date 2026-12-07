#!/bin/bash
cd /tmp; B=$(dirname "$0")/bench2.py
while pgrep -f "bench2.py img xlmrb caltech" >/dev/null; do sleep 10; done
for j in "xlmrb coco native" "vitb32_q8 caltech app" "vitb32 coco1k full" "vitb32 coco1k grid4" "vitb32 caltech full"; do
  echo "START $j $(date -u +%T)"; python3 -I $B img $j 2 2>&1 | grep -vi warning || echo "FAIL $j"; done; echo "DONE q1"
