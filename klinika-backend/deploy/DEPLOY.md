# BaxaMed'ni o'z serverida (VPS) ishga tushirish

> Bepul usul (uy kompyuteri + Cloudflare): [HOME-TUNNEL.md](HOME-TUNNEL.md).

Natija: sayt `https://baxamed.uz` manzilida ochiladi, HTTPS (qulfcha belgisi) bilan. `www.baxamed.uz` va `http://` manzillari avtomatik `https://baxamed.uz` ga o'tadi.

Sxema:

```
Internet ──443/80──► Caddy (HTTPS sertifikat) ──► web (nginx + React) ──/api──► api (Spring Boot) ──► db, redis
                                                                                      backup (har kuni 02:30)
```

Tashqariga faqat 80 va 443 portlar ochiq. Baza, Redis va API faqat serverning ichki tarmog'ida.

---

## 0. Nima kerak

| | |
|---|---|
| **Server (VPS)** | Ubuntu 24.04 (yoki 22.04), kamida **2 GB RAM** (4 GB tavsiya), 2 vCPU, 40 GB disk, doimiy (statik) IP manzil |
| **Domen** | baxamed.uz (sizda bor) |
| **Kompyuteringizda** | PowerShell (Windows'da bor): `ssh` va `scp` buyruqlari |

**Server qayerda bo'lishi kerak?** O'zbekiston qonuniga ko'ra fuqarolarning shaxsiy ma'lumotlari O'zbekiston hududidagi serverlarda saqlanishi shart. Sayt **faqat portfolio va namoyish uchun** (soxta ma'lumotlar) bo'lsa, server istalgan davlatda bo'lishi mumkin. **Haqiqiy bemorlar** ro'yxatdan o'tadigan bo'lsa, serverni O'zbekistondagi hosting provayderdan oling.

Uydagi kompyuterni server qilish tavsiya etilmaydi: IP manzil o'zgarib turadi, provayder 80/443 portlarni yopib qo'ygan bo'lishi mumkin, kompyuter o'chsa sayt ham o'chadi.

---

## 1. DNS: domenni serverga qaratish

Domenni sotib olgan joyingizning (registrator) boshqaruv panelida, **DNS yozuvlari** bo'limida:

| Turi | Nomi (Host) | Qiymati | TTL |
|---|---|---|---|
| A | `@` | serveringiz IP manzili, masalan `185.10.20.30` | 3600 |
| A | `www` | o'sha IP manzil | 3600 |

- Shu nomdagi eski `A` yoki `AAAA` yozuvlari (masalan, registratorning "parking" sahifasi) bo'lsa, ularni o'chiring.
- Agar registrator "NS serverlar" so'rasa, uning o'z NS serverlarini qoldiring.
- O'zgarish bir necha daqiqadan bir necha soatgacha tarqaladi. Tekshirish (PowerShell):

```powershell
nslookup baxamed.uz
nslookup www.baxamed.uz
```

Ikkalasi ham serveringiz IP manzilini ko'rsatsa, keyingi qadamga o'ting. **Buni 5-qadamdan oldin bajaring**: sertifikat faqat DNS to'g'ri bo'lganda olinadi.

---

## 2. Serverga kirish

Hosting sizga IP manzil va root paroli (yoki SSH kalit) beradi. PowerShell'da:

```powershell
ssh root@185.10.20.30
```

Birinchi marta "Are you sure you want to continue connecting" deb so'raydi: `yes` deb yozing.

---

## 3. Loyiha fayllarini serverga ko'chirish

Kompyuteringizda, zip fayllar turgan papkada (PowerShell, serverga kirmasdan):

```powershell
scp klinika-backend-16.0.1.zip klinika-frontend-16.0.1.zip root@185.10.20.30:/root/
```

Serverda:

```bash
apt-get update && apt-get install -y unzip
mkdir -p /opt/baxamed && cd /opt/baxamed
unzip -o /root/klinika-backend-16.0.1.zip
unzip -o /root/klinika-frontend-16.0.1.zip
ls    # klinika-backend  klinika-frontend
```

---

## 4. Serverni tayyorlash (bir marta)

Docker, xavfsizlik devori (faqat 22, 80, 443 portlar) va swap o'rnatiladi:

```bash
sh /opt/baxamed/klinika-backend/deploy/setup-server.sh
```

---

## 5. Sozlamalar va ishga tushirish

```bash
cd /opt/baxamed/klinika-backend
sh deploy/gen-env.sh baxamed.uz sizning@email.uz
```

Skript `.env` faylini tasodifiy kuchli parollar bilan yaratadi va **admin parolini ekranga chiqaradi: uni yozib oling.** Kerak bo'lsa, `nano .env` bilan oching (masalan, `DEMO_DATA` yoki email sozlamalari uchun).

Ishga tushirish:

```bash
docker compose -f docker-compose.prod.yml --profile vps up -d --build
```

Birinchi yig'ish 5–15 daqiqa davom etadi (Maven va npm paketlari yuklanadi). Keyin kuzating:

```bash
docker compose -f docker-compose.prod.yml ps                 # hammasi "running" / "healthy"
docker compose -f docker-compose.prod.yml logs -f api        # "Started KlinikaApplication" chiqguncha (≈1–2 daqiqa)
docker compose -f docker-compose.prod.yml logs caddy         # "certificate obtained successfully"
```

Loglardan chiqish: `Ctrl+C` (konteynerlar ishlashda davom etadi).

---

## 6. Tekshirish

1. Brauzerda `https://baxamed.uz` ni oching: qulfcha belgisi bo'lishi kerak.
2. `http://baxamed.uz` va `https://www.baxamed.uz` ham `https://baxamed.uz` ga o'tishi kerak.
3. `admin@baxamed.uz` va 5-qadamdagi parol bilan kiring.
4. **Darhol:** Profil → parolni almashtiring va 2 bosqichli kirishni yoqing.
5. Admin → Tizim: "Zaxira nusxalar" bo'limida xizmat ishlayotgani ko'rinadi. "Hozir nusxa olish" bosib sinab ko'ring.
6. Telefondan ham oching (mobil internet orqali, Wi-Fi'siz).

---

## 7. Yangi versiyani o'rnatish

Yangi zip'larni 3-qadamdagidek serverga ko'chiring va oching, keyin:

```bash
cd /opt/baxamed/klinika-backend
docker compose -f docker-compose.prod.yml --profile vps up -d --build
```

Baza, yuklangan fayllar, sertifikat va `.env` saqlanib qoladi (ular alohida hajmlarda va papkalarda). Yangi versiyada fayllar o'chirilgan bo'lsa, ularni serverda ham `rm` bilan o'chiring (har bir versiya izohida yoziladi).

---

## 8. Zaxira nusxalar

Har kuni 02:30 da baza va yuklangan fayllar `/opt/baxamed/klinika-backend/backups` papkasiga yoziladi (7 kunlik va 4 haftalik). **Server butunlay ishdan chiqsa, ular ham yo'qoladi**, shuning uchun vaqti-vaqti bilan kompyuteringizga ko'chiring (PowerShell):

```powershell
scp -r root@185.10.20.30:/opt/baxamed/klinika-backend/backups .\baxamed-backups
```

Nusxadan tiklash (tiklashdan oldin joriy baza avtomatik saqlab qo'yiladi):

```bash
cd /opt/baxamed/klinika-backend
ls backups/daily                                   # kerakli faylni tanlang
docker compose -f docker-compose.prod.yml stop api
docker compose -f docker-compose.prod.yml exec backup sh /backup/restore.sh klinika_2026-12-03_023000.dump
docker compose -f docker-compose.prod.yml start api
```

---

## 9. Muammo bo'lsa

| Belgi | Sababi va yechimi |
|---|---|
| Caddy logida `challenge failed` / sertifikat olinmadi | DNS hali serverga qaramayapti (1-qadam, `nslookup`) yoki 80-port yopiq (hosting panelidagi firewall). Tuzatgach: `docker compose -f docker-compose.prod.yml --profile vps restart caddy` |
| Sayt `502` yoki "Bad gateway" | API hali ishga tushmoqda (1–2 daqiqa kuting) yoki xato: `logs api` |
| API logida `Production uchun xavfsiz bo'lmagan sozlamalar` | `.env` da standart parol qolgan. `deploy/gen-env.sh` bilan yarating |
| API qayta-qayta to'xtaydi, `OutOfMemoryError` | Server xotirasi kam: 4 GB RAM'li tarifga o'ting |
| Kirishda "Juda ko'p urinish" | Chastota cheklovi: 1 daqiqa kuting |
| Email kelmaydi | `.env` da `MAIL_ENABLED=true` va SMTP ma'lumotlari, keyin `up -d` |

Foydali buyruqlar:

```bash
docker compose -f docker-compose.prod.yml restart api      # API'ni qayta ishga tushirish
docker compose -f docker-compose.prod.yml down             # hammasini to'xtatish (ma'lumotlar saqlanadi)
df -h && free -h                                           # disk va xotira
```

**Hech qachon** `docker compose down -v` bajarmang: `-v` bazani va fayllarni o'chirib yuboradi.
