#!/usr/bin/env bash
set -euo pipefail
if ! grep -q '^GatewayPorts clientspecified' /etc/ssh/sshd_config; then
  echo 'GatewayPorts clientspecified' >> /etc/ssh/sshd_config
fi
systemctl reload sshd 2>/dev/null || systemctl reload ssh 2>/dev/null || true
grep '^GatewayPorts' /etc/ssh/sshd_config
docker ps --format '{{.Names}} {{.Status}}'
echo '---MEESHO KEYS---'
grep -E '^MEESHO_' /opt/catalog-studio/.env.gcp | cut -d= -f1
echo '---INTERNAL KEY SET---'
grep -E '^INTERNAL_API_KEY=' /opt/catalog-studio/.env.gcp | sed 's/=.*/=set/'
