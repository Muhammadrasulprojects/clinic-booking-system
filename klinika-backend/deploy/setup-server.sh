#!/bin/sh
# Yangi Ubuntu 22.04/24.04 serverni tayyorlaydi: Docker, xavfsizlik devori (faqat 22, 80, 443) va swap.
# Ishlatish (root sifatida):  sh setup-server.sh
set -e
if [ "$(id -u)" != "0" ]; then echo "root sifatida ishga tushiring: sudo sh setup-server.sh"; exit 1; fi

echo "== Tizimni yangilash =="
apt-get update -y && DEBIAN_FRONTEND=noninteractive apt-get upgrade -y
apt-get install -y ca-certificates curl ufw git unzip

echo "== Docker =="
if ! command -v docker >/dev/null 2>&1; then
  curl -fsSL https://get.docker.com | sh
fi
systemctl enable --now docker

echo "== Xavfsizlik devori: faqat SSH, HTTP, HTTPS =="
ufw allow 22/tcp
ufw allow 80/tcp
ufw allow 443/tcp
ufw allow 443/udp
ufw --force enable

echo "== Swap (xotira kam bo'lsa Java to'xtab qolmasligi uchun) =="
if ! swapon --show | grep -q .; then
  fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
  echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

timedatectl set-timezone Asia/Tashkent || true
echo "Tayyor. Endi loyiha papkalarini /opt/baxamed ga ko'chiring (DEPLOY.md, 4-qadam)."
