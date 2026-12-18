#!/bin/sh
# Bitta zaxira nusxa:
#   1) pg_dump (siqilgan, -Fc) -> /backups/daily/klinika_YYYY-MM-DD_HHMMSS.dump
#   2) tiklash sinovi: nusxa vaqtinchalik bazaga tiklanadi va jadvallar/qabullar soni asl baza bilan solishtiriladi
#   3) yuklangan fayllar (tahlil natijalari): /backups/files ga nusxa; yakshanba kuni arxiv (.tar.gz)
#   4) eskilarini o'chirish: 7 ta kunlik, 4 ta haftalik, 12 ta oylik qoladi (16.12: oylik — har oyning birinchi
#      muvaffaqiyatli nusxasi, bir yil orqaga qaytish mumkin)
#   5) natija /backups/status.json ga yoziladi (admin "Tizim" sahifasida ko'rinadi)
set -u
B=${BACKUP_ROOT:-/backups}
FILES_DIR=${FILES_DIR:-/files}
DB=${PGDATABASE:-klinika}
CHECK_DB="${DB}_restore_check"
KEEP_DAILY=${KEEP_DAILY:-7}
KEEP_WEEKLY=${KEEP_WEEKLY:-4}
KEEP_MONTHLY=${KEEP_MONTHLY:-12}
LOCK=/tmp/backup.lock

# Bir vaqtda ikkita nusxa olinmasin
if ! mkdir "$LOCK" 2>/dev/null; then
  echo "$(date '+%F %T') boshqa nusxa olinmoqda, o'tkazib yuborildi"
  exit 0
fi
trap 'rmdir "$LOCK"' EXIT

START=$(date +%s)
STAMP=$(date +%Y-%m-%d_%H%M%S)
FILE="$B/daily/klinika_$STAMP.dump"
mkdir -p "$B/daily" "$B/weekly" "$B/monthly" "$B/files"

status() { # ok restore message
  SIZE=0
  [ -f "$FILE" ] && SIZE=$(stat -c %s "$FILE")
  NOW=$(date '+%Y-%m-%dT%H:%M:%S')
  MSG=$(printf '%s' "$3" | tr '"\\\n' "'/ ")
  cat > "$B/status.json.tmp" <<JSON
{"time":"$NOW","ok":$1,"file":"$(basename "$FILE")","sizeBytes":$SIZE,"restoreCheck":"$2","tables":${TABLES:-0},"appointments":${APPTS:-0},"filesCount":${FILES_COUNT:-0},"durationSeconds":$(( $(date +%s) - START )),"message":"$MSG"}
JSON
  mv "$B/status.json.tmp" "$B/status.json"
}

echo "$(date '+%F %T') nusxa olinmoqda: $FILE"
if ! pg_dump -d "$DB" -Fc -Z 6 -f "$FILE.part"; then
  rm -f "$FILE.part"
  FILE="$FILE.part" # nusxa yo'q: holatda hajm 0 ko'rinsin
  status false failed "pg_dump xato berdi (baza ishlayaptimi?)"
  echo "$(date '+%F %T') XATO: pg_dump"
  exit 1
fi
mv "$FILE.part" "$FILE"

# ---- Tiklash sinovi: nusxa haqiqatan tiklanadimi? ----
RESTORE=ok
MESSAGE=""
dropdb --if-exists "$CHECK_DB" >/dev/null 2>&1
if createdb "$CHECK_DB" && pg_restore --no-owner --exit-on-error -d "$CHECK_DB" "$FILE" >/dev/null 2>"$B/restore-check.log"; then
  TABLES=$(psql -tA -d "$CHECK_DB" -c "SELECT count(*) FROM information_schema.tables WHERE table_schema='public'")
  APPTS=$(psql -tA -d "$CHECK_DB" -c "SELECT count(*) FROM appointments")
  SRC_APPTS=$(psql -tA -d "$DB" -c "SELECT count(*) FROM appointments")
  # Nusxa olingandan keyin yangi qabul qo'shilgan bo'lishi mumkin: tiklangani asldan ko'p bo'lmasligi kerak
  if [ "${APPTS:-0}" -gt "${SRC_APPTS:-0}" ] || [ "${TABLES:-0}" -lt 10 ]; then
    RESTORE=mismatch
    MESSAGE="Tiklangan bazada ma'lumot mos kelmadi: jadvallar $TABLES, qabullar $APPTS (asl: $SRC_APPTS)"
  fi
else
  RESTORE=failed
  MESSAGE="Nusxani tiklab bo'lmadi: $(tail -n 3 "$B/restore-check.log" 2>/dev/null)"
fi
dropdb --if-exists "$CHECK_DB" >/dev/null 2>&1

# ---- Yuklangan fayllar ----
if [ -d "$FILES_DIR" ]; then
  cp -a "$FILES_DIR"/. "$B/files/" 2>/dev/null || true
  FILES_COUNT=$(find "$B/files" -type f | wc -l)
fi

# ---- Haftalik nusxa (yakshanba) ----
if [ "$(date +%u)" = "7" ]; then
  cp "$FILE" "$B/weekly/"
  if [ -d "$FILES_DIR" ]; then
    tar -czf "$B/weekly/files_$STAMP.tar.gz" -C "$FILES_DIR" . 2>/dev/null || true
  fi
fi

# ---- Oylik nusxa: shu oyda hali yo'q bo'lsa (faqat tiklash sinovidan o'tgan nusxa) ----
if [ "$RESTORE" = "ok" ] && ! ls "$B"/monthly/klinika_"$(date +%Y-%m)"-*.dump >/dev/null 2>&1; then
  cp "$FILE" "$B/monthly/"
fi

# ---- Eskilarini o'chirish ----
ls -1t "$B"/daily/*.dump 2>/dev/null | tail -n +$((KEEP_DAILY + 1)) | xargs -r rm -f
ls -1t "$B"/weekly/*.dump 2>/dev/null | tail -n +$((KEEP_WEEKLY + 1)) | xargs -r rm -f
ls -1t "$B"/weekly/*.tar.gz 2>/dev/null | tail -n +$((KEEP_WEEKLY + 1)) | xargs -r rm -f
ls -1t "$B"/monthly/*.dump 2>/dev/null | tail -n +$((KEEP_MONTHLY + 1)) | xargs -r rm -f

if [ "$RESTORE" = "ok" ]; then
  status true ok ""
  echo "$(date '+%F %T') tayyor: $(basename "$FILE"), jadvallar $TABLES, qabullar $APPTS, tiklash sinovi o'tdi"
else
  status false "$RESTORE" "$MESSAGE"
  echo "$(date '+%F %T') OGOHLANTIRISH: $MESSAGE"
  exit 1
fi
