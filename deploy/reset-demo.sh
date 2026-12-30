#!/usr/bin/env bash
# Wipes ALL business data and loads the dummy demo data. DEMO DATABASE ONLY.
set -euo pipefail
cd "$(dirname "$0")/.."
set -a; . ./.env.production; set +a
docker compose -f docker-compose.prod.yml --env-file .env.production exec -T db \
  mysql -u"$DB_USER" -p"$DB_PASSWORD" "$DB_NAME" < database/demo-seed.sql
echo "Demo data loaded. Login: demo / (password from the seed, see README)"
