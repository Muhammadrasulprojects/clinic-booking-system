#!/bin/sh
# Admin sahifasidagi "Hozir nusxa olish" tugmasi /backups/request faylini yaratadi.
if [ -f /backups/request ]; then
  rm -f /backups/request
  /opt/backup/run-backup.sh
fi
