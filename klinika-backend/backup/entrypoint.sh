#!/bin/sh
# Zaxira nusxa konteyneri: har kuni 02:30 da (Toshkent) nusxa oladi va har daqiqada admin "Hozir nusxa olish"
# tugmasini bosganmi, tekshiradi. Windows'da fayl CRLF bilan saqlangan bo'lsa ham ishlashi uchun skriptlar
# avval /opt/backup'ga LF ko'rinishida ko'chiriladi.
set -eu
mkdir -p /opt/backup /backups/daily /backups/weekly /backups/monthly
for f in /backup/*.sh; do tr -d '\r' < "$f" > "/opt/backup/$(basename "$f")"; done
chmod +x /opt/backup/*.sh

# crond vazifalarni muhit o'zgaruvchilarisiz ishga tushiradi: baza manzili va parolni faylga saqlab, har safar o'qiymiz
: > /opt/backup/env.sh
for name in PGHOST PGPORT PGUSER PGPASSWORD PGDATABASE TZ KEEP_DAILY KEEP_WEEKLY KEEP_MONTHLY; do
  eval "value=\${$name:-}"
  if [ -n "$value" ]; then
    # Qiymat ichidagi ' belgisi ham to'g'ri saqlansin
    escaped=$(printf '%s' "$value" | sed "s/'/'\\\\''/g")
    printf "export %s='%s'\n" "$name" "$escaped" >> /opt/backup/env.sh
  fi
done
chmod 600 /opt/backup/env.sh

mkdir -p /etc/crontabs
cat > /etc/crontabs/root <<CRON
${BACKUP_CRON:-30 2 * * *} . /opt/backup/env.sh && /opt/backup/run-backup.sh >> /backups/backup.log 2>&1
* * * * * . /opt/backup/env.sh && /opt/backup/check-request.sh >> /backups/backup.log 2>&1
CRON

echo "$(date '+%Y-%m-%d %H:%M:%S') backup xizmati ishga tushdi, jadval: ${BACKUP_CRON:-30 2 * * *}" >> /backups/backup.log

# Hali birorta nusxa bo'lmasa (birinchi ishga tushish), darhol bittasini olamiz
if [ -z "$(ls -A /backups/daily 2>/dev/null)" ]; then
  /opt/backup/run-backup.sh >> /backups/backup.log 2>&1 || true
fi

exec crond -f -l 8 -c /etc/crontabs
