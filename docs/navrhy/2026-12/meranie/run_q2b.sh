#!/bin/bash
cd /tmp; B=$(dirname "$0")/bench2.py
while pgrep -f "bench2.py img siglip2 caltech" >/dev/null; do sleep 10; done
for j in "siglip2 coco native" "siglip2_q8 caltech native" "siglip2 coco1k app" "siglip2 coco1k grid4"; do
  echo "START $j $(date -u +%T)"; python3 -I $B img $j 2 2>&1 | grep -vi warning || echo "FAIL $j"; done; echo "DONE q2"
