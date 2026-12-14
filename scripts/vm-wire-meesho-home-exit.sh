#!/usr/bin/env bash
set -eu
ENV=/opt/catalog-studio/.env.gcp
cd /opt/catalog-studio
if grep -q '^MEESHO_BROWSER_WORKER_URL=' "$ENV"; then
  sed -i 's|^MEESHO_BROWSER_WORKER_URL=.*|MEESHO_BROWSER_WORKER_URL=http://host.docker.internal:18091|' "$ENV"
else
  echo 'MEESHO_BROWSER_WORKER_URL=http://host.docker.internal:18091' >> "$ENV"
fi
# Home-exit login does not use a rented proxy.
if grep -q '^MEESHO_BROWSER_PROXY_URL=' "$ENV"; then
  sed -i 's|^MEESHO_BROWSER_PROXY_URL=.*|MEESHO_BROWSER_PROXY_URL=|' "$ENV"
fi
grep -E '^MEESHO_BROWSER_WORKER_URL=' "$ENV"
docker compose --env-file .env.gcp -f docker-compose.yml -f docker-compose.gcp.yml up -d --no-deps --force-recreate platform-api
docker inspect catalog-studio-platform-api-1 --format '{{json .HostConfig.ExtraHosts}}'
echo '---curl from host after tunnel expected---'
curl -sS --max-time 5 http://127.0.0.1:18091/health || echo 'tunnel not up yet'
