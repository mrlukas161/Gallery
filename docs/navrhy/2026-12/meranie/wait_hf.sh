#!/bin/bash
# skusa dostupnost huggingface.co, max 8 pokusov, odstup 300 s
for i in 1 2 3 4 5 6 7 8; do
  c=$(curl -sI -o /dev/null -m 20 -w '%{http_code}' https://huggingface.co/api/models/immich-app/ViT-B-32__openai)
  echo "$(date -u +%H:%M:%S) pokus $i: $c"
  if [ "$c" = "200" ]; then exit 0; fi
  [ $i -lt 8 ] && sleep 300
done
exit 1
