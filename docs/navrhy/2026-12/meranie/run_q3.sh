#!/bin/bash
cd /tmp; B=$(dirname "$0")/bench2.py
while pgrep -f "run_q1b.sh" >/dev/null; do sleep 10; done
for j in "siglip2_w8 caltech native" "siglip2_w4 caltech native"; do
  echo "START $j $(date -u +%T)"; python3 -I $B img $j 2 2>&1 | grep -vi warning || echo "FAIL $j"; done; echo "DONE q3"
