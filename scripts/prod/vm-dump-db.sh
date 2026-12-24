#!/usr/bin/env bash
# Dump Catalog Studio production databases from the VM Postgres container.
# Writes custom-format dumps only. Does not print credentials.
set -euo pipefail

OUT_DIR="${1:-/tmp/cs-prod-dumps}"
mkdir -p "$OUT_DIR"
chmod 700 "$OUT_DIR"

PG_CONTAINER="$(sudo docker ps --format '{{.Names}}' | grep -E 'postgres' | head -n1 || true)"
if [[ -z "$PG_CONTAINER" ]]; then
  echo "Postgres container not found"
  exit 1
fi

echo "postgres_container=$PG_CONTAINER"
for db in catalog_studio catalog_studio_supplier catalog_studio_support; do
  echo "dumping $db"
  sudo docker exec "$PG_CONTAINER" pg_dump -U catalog_studio -Fc --no-owner --no-acl "$db" > "$OUT_DIR/$db.dump"
  sudo chmod 600 "$OUT_DIR/$db.dump"
  ls -l "$OUT_DIR/$db.dump" | awk '{print $5, $9}'
done
echo "dump_done=1"
