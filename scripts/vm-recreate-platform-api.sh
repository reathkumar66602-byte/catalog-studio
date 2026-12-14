#!/usr/bin/env bash
set -eu
cd /opt/catalog-studio
docker compose --env-file .env.gcp -f docker-compose.yml -f docker-compose.gcp.yml up -d --no-deps --force-recreate platform-api
docker inspect catalog-studio-platform-api-1 --format 'extra_hosts={{json .HostConfig.ExtraHosts}}'
docker exec catalog-studio-platform-api-1 printenv MEESHO_BROWSER_WORKER_URL
docker exec catalog-studio-platform-api-1 bash -lc 'if [ -n "$INTERNAL_API_KEY" ]; then echo INTERNAL_API_KEY=set; else echo INTERNAL_API_KEY=MISSING; fi'
