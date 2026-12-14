#!/usr/bin/env bash
# Runs a throwaway PostgreSQL cluster inside the project (no Docker needed) on port 5433.
#   scripts/local-postgres.sh start | stop | status
# Needs PostgreSQL binaries (initdb, pg_ctl, psql) on PATH. Trust auth, local connections only: dev use only.
set -euo pipefail
cd "$(dirname "$0")/.."
DATA=.local-pg
PORT=${PGPORT_LOCAL:-5433}
case "${1:-start}" in
  start)
    if [ ! -d "$DATA" ]; then
      initdb -D "$DATA" -U bible --auth=trust -E UTF8 --locale=C >/dev/null
      echo "listen_addresses = 'localhost'" >> "$DATA/postgresql.conf"
    fi
    pg_ctl -D "$DATA" -o "-p $PORT" -l "$DATA/server.log" start
    sleep 2
    for db in bible_auction bible_auction_test; do
      psql -h localhost -p "$PORT" -U bible -d postgres -tc "SELECT 1 FROM pg_database WHERE datname='$db'" | grep -q 1 \
        || psql -h localhost -p "$PORT" -U bible -d postgres -c "CREATE DATABASE $db"
    done ;;
  stop) pg_ctl -D "$DATA" stop -m fast ;;
  status) pg_ctl -D "$DATA" status ;;
  *) echo "usage: $0 start|stop|status"; exit 1 ;;
esac
