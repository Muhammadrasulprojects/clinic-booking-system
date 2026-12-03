#!/bin/sh
# Admin sahifasidagi "Hozir nusxa olish" tugmasi /backups/request faylini yaratadi.
# Har daqiqada "tirikman" belgisi: admin sahifasi xizmat to'xtab qolganini shundan biladi.
date '+%Y-%m-%dT%H:%M:%S' > /backups/heartbeat
if [ -f /backups/request ]; then
  rm -f /backups/request
  /opt/backup/run-backup.sh
fi
