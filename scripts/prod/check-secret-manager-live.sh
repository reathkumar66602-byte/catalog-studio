#!/usr/bin/env bash
# Print Secret Manager live status only. Never prints secret values.
set -euo pipefail

for service in \
  catalog-studio-platform-api-1 \
  catalog-studio-supplier-service-1 \
  catalog-studio-support-service-1 \
  catalog-studio-billing-ledger-service-1 \
  catalog-studio-catalog-search-service-1
do
  flag="$(sudo docker exec "$service" printenv GCP_SECRET_MANAGER_ENABLED || true)"
  project="$(sudo docker exec "$service" printenv GCP_PROJECT_ID || true)"
  key_len="$(sudo docker exec "$service" sh -c 'printf %s "$DATA_ENCRYPTION_KEY" | wc -c')"
  loaded="$(sudo docker logs "$service" 2>&1 | grep -c "Secret Manager loaded 12 credential" || true)"
  echo "service=${service} flag=${flag} project=${project} data_key_chars=${key_len} loaded_lines=${loaded}"
done
