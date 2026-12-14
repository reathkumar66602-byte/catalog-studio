#!/usr/bin/env bash
set -eu
docker exec catalog-studio-platform-api-1 printenv SPRING_PROFILES_ACTIVE
docker exec catalog-studio-platform-api-1 bash -lc 'curl -sS -o /tmp/p.json -w "from_container:%{http_code}\n" --max-time 20 -H "X-Internal-Api-Key: $INTERNAL_API_KEY" http://host.docker.internal:18091/health'
docker exec catalog-studio-platform-api-1 bash -lc 'curl -sS -o /tmp/p.json -w "probe_from_container:%{http_code}\n" --max-time 90 -H "X-Internal-Api-Key: $INTERNAL_API_KEY" http://host.docker.internal:18091/v1/probe'
docker exec catalog-studio-platform-api-1 cat /tmp/p.json
echo
docker logs catalog-studio-platform-api-1 --since 5m 2>&1 | grep -i meesho | tail -20
