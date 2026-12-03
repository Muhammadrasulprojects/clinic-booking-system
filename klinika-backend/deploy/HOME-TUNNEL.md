# baxamed.uz: o'z kompyuterimdan, bepul (Cloudflare Tunnel)

Sayt kompyuteringizdagi Docker'da ishlaydi, Cloudflare esa uni `https://baxamed.uz` manzilida internetga chiqaradi.

- **Bepul.** Port ochish, doimiy IP va server kerak emas. HTTPS (qulfcha belgisi) Cloudflare'dan.
- **Shart:** sayt kompyuter yoniq va Docker Desktop ishlab turgandagina ochiladi.

```
Foydalanuvchi ──HTTPS──► Cloudflare ◄──tunnel (kompyuteringiz o'zi ulanadi)── cloudflared ──► web (nginx+React) ──► api ──► db, redis
```

Jami taxminan 30–40 daqiqa ish, ustiga DNS o'zgarishini kutish (bir necha soatgacha).

---

## 1. Cloudflare'da akkaunt va domen

1. <https://dash.cloudflare.com/sign-up> da ro'yxatdan o'ting (bepul).
2. **Add a domain** (yoki "Onboard a domain") → `baxamed.uz` → tarif: **Free**.
3. Cloudflare mavjud DNS yozuvlarini o'qiydi. Ro'yxatda `baxamed.uz` yoki `www` uchun eski `A`/`CNAME` yozuvlar bo'lsa (registratorning "parking" sahifasi), **ularni o'chiring**: tunnel o'z yozuvlarini 3-qadamda o'zi qo'shadi.
4. Oxirida Cloudflare **ikkita nameserver** beradi, masalan:
   ```
   anna.ns.cloudflare.com
   bob.ns.cloudflare.com
   ```
   Ularni yozib oling.

## 2. Domen panelida NS serverlarni almashtirish

Domenni sotib olgan joyingizning (registrator) panelida, baxamed.uz → **NS serverlar / DNS serverlar** bo'limida eskilarini o'chirib, Cloudflare bergan ikkitasini yozing va saqlang.

Kuting: odatda 1–3 soat, ba'zan 24 soatgacha. Domen faollashganda Cloudflare email yuboradi, panelda esa domen holati **Active** bo'ladi. Shu vaqt ichida 3–4 qadamlarni bajarib turish mumkin.

## 3. Tunnel yaratish va tokenni olish

1. Cloudflare panelida: **Zero Trust** → **Networks** → **Tunnels** (yangi panelda: **Networks** → **Connectors** → **Cloudflare Tunnels**).
   Zero Trust birinchi marta ochilsa, jamoa nomini (istalgan, masalan `baxamed`) va **Free** tarifini so'raydi.
2. **Create a tunnel** → turi **Cloudflared** → nomi: `baxamed` → **Save**.
3. "Choose your environment" sahifasida **Docker** ni tanlang. Ko'rsatilgan buyruq shunday:
   ```
   docker run cloudflare/cloudflared:latest tunnel --no-autoupdate run --token eyJhIjoi...
   ```
   **`--token` dan keyingi uzun qatorni** (`eyJ...` bilan boshlanadi) nusxalang. Buyruqni o'zini ishga tushirmang. **Next**.
4. **Public hostname** (yangi panelda: "Published application routes") qo'shing:

   | Subdomain | Domain | Service type | URL |
   |---|---|---|---|
   | *(bo'sh)* | baxamed.uz | HTTP | `web:80` |
   | `www` | baxamed.uz | HTTP | `web:80` |

   Birinchisini saqlang, keyin tunnel sahifasida **Add a public hostname** bilan ikkinchisini qo'shing. `web` — saytning Docker ichidagi nomi, uni aynan shunday yozing.
5. Cloudflare panelida, baxamed.uz → **SSL/TLS** → **Edge Certificates** → **Always Use HTTPS**: yoqing.

## 4. Kompyuterda sozlash (bir marta)

Docker Desktop yoqilgan bo'lsin. PowerShell'da:

```powershell
cd C:\Users\user\Desktop\Clinic\klinika-backend

# Lokal (ishlab chiqish) to'plamini to'xtating: xotira tejaladi. Ma'lumotlari o'chmaydi.
docker compose down

# Production parollari bilan .env yaratish (admin parolini ekrandan yozib oling!)
powershell -ExecutionPolicy Bypass -File deploy\gen-env.ps1 baxamed.uz

# .env ni oching va oxirgi qatorga 3-qadamdagi tokenni qo'ying: TUNNEL_TOKEN=eyJhIjoi...
notepad .env
```

**Muhim:** production sozlamalari lokal ishlab chiqish bazasidan **alohida** (o'z bazasi, o'z fayllari). Lokal bazangizdagi sinov yozuvlari saytga chiqmaydi.

## 5. Ishga tushirish

```powershell
docker compose -f docker-compose.prod.yml --profile tunnel up -d --build
```

Birinchi yig'ish 5–15 daqiqa davom etadi. Keyin:

```powershell
docker compose -f docker-compose.prod.yml ps                  # hammasi Up / healthy
docker compose -f docker-compose.prod.yml logs -f api         # "Started KlinikaApplication" (≈1–2 daqiqa)
docker compose -f docker-compose.prod.yml logs cloudflared    # "Registered tunnel connection" (4 marta)
```

Cloudflare panelidagi tunnel holati **Healthy** bo'ladi.

## 6. Tekshirish

1. Telefonda, **Wi-Fi'ni o'chirib** (mobil internet orqali), `https://baxamed.uz` ni oching.
2. `https://www.baxamed.uz` ham ochilishi kerak.
3. `admin@baxamed.uz` va 4-qadamdagi parol bilan kiring. **Darhol:** Profil → parolni almashtiring va 2 bosqichli kirishni yoqing.
4. Demo akkauntlar (shifokor, registrator, laborant) bilan kirib ko'ring. Ish beruvchilarga shu akkauntlarni berasiz.

## 7. Sayt doim ochiq turishi uchun

- **Docker Desktop** → Settings → General → **Start Docker Desktop when you sign in to your computer**: yoqing. Konteynerlar Docker yonishi bilan o'zi ishga tushadi.
- **Windows** → Sozlamalar → Tizim → Quvvat → **Uyqu rejimi: Hech qachon** (rozetkaga ulangan holatda). Kompyuter uxlasa, sayt ham "uxlaydi".
- Kompyuter qayta yonganda Windows'ga kirish kerak (Docker Desktop foydalanuvchi kirgandan keyin ishga tushadi).
- Kompyuter o'chiq bo'lsa, saytda Cloudflare'ning "Error 1033" sahifasi chiqadi. Kompyuter yongach, sayt o'zi tiklanadi.

## 8. Yangi versiyani o'rnatish

Yangi zip'larni avvalgidek eski papkalar ustidan oching, keyin:

```powershell
cd C:\Users\user\Desktop\Clinic\klinika-backend
docker compose -f docker-compose.prod.yml --profile tunnel up -d --build
```

Baza, fayllar va `.env` saqlanib qoladi.

Lokal ishlab chiqish (`docker compose up` va `npm run dev`) avvalgidek ishlaydi va production'ga tegmaydi. Ikkalasini birga yoqsangiz, kompyuterda kamida 8 GB RAM bo'lishi kerak.

## 9. Muammo bo'lsa

| Belgi | Sababi va yechimi |
|---|---|
| Brauzerda "This site can't be reached" / DNS xatosi | NS hali almashmagan: Cloudflare'da domen **Active** bo'lishini kuting (2-qadam) |
| Cloudflare **Error 1033** | Tunnel ulanmagan: Docker ishlayaptimi, `.env` da `TUNNEL_TOKEN` to'g'rimi? `logs cloudflared` |
| Cloudflare **Error 502** / "Bad gateway" | API hali ishga tushmoqda (1–2 daqiqa kuting) yoki hostname URL'i `web:80` emas |
| API logida `Production uchun xavfsiz bo'lmagan sozlamalar` | `.env` da standart parol qolgan: `.env` ni boshqa nomga o'zgartirib, `gen-env.ps1` ni qayta ishga tushiring |
| API logida `password authentication failed` | Baza boshqa parol bilan yaratilgan. `.env` dagi `DB_PASSWORD` ni o'zgartirmang. Hali muhim ma'lumot bo'lmasa: `docker compose -f docker-compose.prod.yml down -v` (production bazani **o'chiradi**), keyin 5-qadam |

## 10. Parolni unutdim

- **Bemor:** "Parolni unutdim" sahifasi. Email yoki Telegram ulangan bo'lsa, havola o'sha yerga boradi. Ulanmagan bo'lsa, registrator **Qabulxona → bemorni toping → "Bemor paroli"** tugmasi bilan vaqtinchalik parol beradi. Bemor u bilan kirib, darhol o'z parolini qo'yadi.
- **Xodim (shifokor, registrator, laborant):** admin **Foydalanuvchilar → "Vaqtinchalik parol"** bilan beradi.
- **Adminning o'zi:** `.env` ni oching va ikki qatorni o'zgartiring:
  ```
  ADMIN_PASSWORD=YangiVaqtinchalikParol123
  RESET_ADMIN_PASSWORD=true
  ```
  Keyin `docker compose -f docker-compose.prod.yml --profile tunnel up -d` bajaring. Natijada admin paroli shu parolga qaytadi, 2 bosqichli kirish o'chadi va barcha eski sessiyalar chiqib ketadi. Shu parol bilan kiring va yangi parol qo'ying. **Keyin albatta** `.env` da `RESET_ADMIN_PASSWORD=false` qilib, yana `up -d` bajaring. Aks holda har qayta ishga tushganda parol qaytadan tiklanadi.

Demo akkauntlarning paroli yo'q: ular "Demo sifatida kirish" tugmasi bilan kiradi.

**Hech qachon** sababsiz `down -v` bajarmang: `-v` production bazasi va fayllarini o'chiradi.

Zaxira nusxalar `klinika-backend\backups` papkasida (har kuni 02:30, kompyuter yoniq bo'lsa). Ularni vaqti-vaqti bilan boshqa diskka yoki flesh-xotiraga ko'chiring.
