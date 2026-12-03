#!/bin/sh
# .env faylini yaratadi: tasodifiy kuchli parollar va kalitlar bilan.
# Ishlatish (klinika-backend papkasida):  sh deploy/gen-env.sh baxamed.uz siz@gmail.com
set -e
DOMAIN="${1:-baxamed.uz}"
EMAIL="${2:-admin@$DOMAIN}"
if [ -f .env ]; then
  echo ".env allaqachon bor. Eski parollar yo'qolmasligi uchun ustidan yozilmadi."
  echo "Qaytadan yaratish kerak bo'lsa, avval uni boshqa nomga o'zgartiring."
  exit 1
fi
rand() { head -c 96 /dev/urandom | base64 | tr -d '/+=\n' | cut -c1-"$1"; }
ADMIN_PASS="Bx-$(rand 14)"
cat > .env <<ENV
# BaxaMed production sozlamalari. Bu faylni hech kimga bermang va git'ga qo'shmang.
DOMAIN=$DOMAIN
# Let's Encrypt sertifikat muddati haqida ogohlantirish shu manzilga keladi
ACME_EMAIL=$EMAIL

DB_PASSWORD=$(rand 32)
JWT_SECRET=$(rand 64)

# Birinchi ishga tushganda yaratiladigan admin akkaunti. Kirgandan keyin parolni almashtiring
# va 2 bosqichli kirishni yoqing.
ADMIN_EMAIL=admin@$DOMAIN
ADMIN_PASSWORD=$ADMIN_PASS

# true: namunaviy shifokorlar va demo xodimlar (portfolio/namoyish uchun).
# Haqiqiy klinika ishlatadigan bo'lsa: false (bo'sh bazada yaratiladi, keyin o'zgartirish ta'sir qilmaydi).
DEMO_DATA=true

# Email (parolni tiklash, eslatmalar). Hozircha o'chiq. Yoqish uchun SMTP ma'lumotlarini yozing,
# masalan Gmail: MAIL_HOST=smtp.gmail.com, MAIL_PORT=587, MAIL_USERNAME=..., MAIL_PASSWORD=<ilova paroli>
MAIL_ENABLED=false
MAIL_HOST=
MAIL_PORT=587
MAIL_USERNAME=
MAIL_PASSWORD=
MAIL_FROM=BaxaMed klinikasi <no-reply@$DOMAIN>

# @BotFather bergan token (ixtiyoriy)
TELEGRAM_BOT_TOKEN=

# Admin parolini unutsangiz: true qilib qayta ishga tushiring, kirgach yana false qiling
RESET_ADMIN_PASSWORD=false

# Faqat uy kompyuteri + Cloudflare Tunnel usulida: Cloudflare bergan tunnel tokeni
TUNNEL_TOKEN=
ENV
chmod 600 .env
echo ".env yaratildi."
echo "Admin: admin@$DOMAIN  parol: $ADMIN_PASS"
echo "Parolni hozir xavfsiz joyga yozib oling (u .env faylida ham bor)."
