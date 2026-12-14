#!/usr/bin/env bash
set -eu
KEY=$(grep ^INTERNAL_API_KEY= /opt/catalog-studio/.env.gcp | cut -d= -f2- | tr -d '\r')
echo "keylen=${#KEY}"
curl -sS -o /tmp/meesho-probe.json -w "http:%{http_code}\n" --max-time 90 \
  -H "X-Internal-Api-Key: ${KEY}" \
  http://127.0.0.1:18091/v1/probe
cat /tmp/meesho-probe.json
echo
docker exec catalog-studio-platform-api-1 bash -lc 'echo dockeylen=${#INTERNAL_API_KEY}'
