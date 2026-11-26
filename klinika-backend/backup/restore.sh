#!/bin/sh
# Nusxadan TIKLASH (joriy bazadagi ma'lumotlar nusxadagisi bilan almashtiriladi!).
# Ishlatish (README: "Zaxira nusxadan tiklash"):
#   docker compose stop api
#   docker compose exec backup sh /backup/restore.sh klinika_2026-11-25_023000.dump
#   docker compose start api
set -eu
NAME="${1:-}"
DB=${PGDATABASE:-klinika}
if [ -z "$NAME" ]; then
  echo "Fayl nomini bering. Mavjud nusxalar:"
  ls -1t /backups/daily /backups/weekly 2>/dev/null
  exit 1
fi
FILE="/backups/daily/$NAME"
[ -f "$FILE" ] || FILE="/backups/weekly/$NAME"
[ -f "$FILE" ] || { echo "Topilmadi: $NAME"; exit 1; }

echo "DIQQAT: '$DB' bazasi '$NAME' nusxasi bilan almashtiriladi."
echo "Davom etish uchun 10 soniya ichida Ctrl+C bosmang..."
sleep 10

# Xavfsizlik uchun joriy holatdan ham nusxa olamiz
SAFETY="/backups/daily/before-restore_$(date +%Y-%m-%d_%H%M).dump"
pg_dump -d "$DB" -Fc -f "$SAFETY" && echo "Joriy holat saqlandi: $SAFETY"

psql -d postgres -c "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname='$DB' AND pid <> pg_backend_pid()" >/dev/null
dropdb "$DB"
createdb "$DB"
pg_restore --no-owner --exit-on-error -d "$DB" "$FILE"
echo "Tiklandi: $NAME. Endi: docker compose start api"
