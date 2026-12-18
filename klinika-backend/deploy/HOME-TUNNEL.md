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

Yangi zip'larni avvalgidek eski papkalar ustidan oching, keyin **bitta buyruq**:

```powershell
cd C:\Users\user\Desktop\Clinic\klinika-backend
powershell -ExecutionPolicy Bypass -File deploy\deploy.ps1
```

Skript quyidagilarni bajaradi:
1. `.env` yo'qolgan bo'lsa, uni Desktop'dagi `baxamed-env-zaxira.txt` dan tiklaydi. Bor bo'lsa, zaxira nusxasini yangilaydi.
2. Saytni qayta yig'adi.
3. API ishga tushishini kutib, versiyani ko'rsatadi.

Yig'ishda xato bo'lsa, sayt eski versiyada ishlashda davom etadi. Baza va fayllar saqlanib qoladi.

Qo'lda o'rnatish ham avvalgidek ishlaydi: `docker compose -f docker-compose.prod.yml --profile tunnel up -d --build`.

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

| Kim | Qanday tiklaydi |
|---|---|
| **Bemor** | "Parolni unutdim" sahifasi: havola emailga keladi (11-bo'lim), Telegram ulangan bo'lsa, u yerga ham. Havola 30 daqiqa amal qiladi va bir marta ishlaydi. Email ham, Telegram ham bo'lmasa: registrator **bemor kartasi → "Parolni tiklash"** bilan vaqtinchalik parol beradi. |
| **Xodim** (shifokor, registrator, laborant, kassir, omborchi) | Admin **Akkauntlar → "Vaqtinchalik parol"** bilan beradi. Telefonini yo'qotgan bo'lsa, admin 2 bosqichli kirishni ham o'chiradi. |
| **Adminning o'zi** | Quyidagi `RESET_ADMIN_PASSWORD` usuli |

Barcha yo'llarda yangi parol qo'yilgach, barcha qurilmalardan chiqiladi. Vaqtinchalik parol bilan kirgan foydalanuvchi esa o'z parolini qo'ymaguncha boshqa sahifa ocha olmaydi.

**Admin parolini tiklash.** `.env` ni oching va ikki qatorni o'zgartiring:
```
ADMIN_PASSWORD=YangiVaqtinchalikParol123
RESET_ADMIN_PASSWORD=true
```
Keyin `docker compose -f docker-compose.prod.yml --profile tunnel up -d` bajaring. Natijada admin paroli shu parolga qaytadi, 2 bosqichli kirish o'chadi va barcha seanslar yopiladi. Shu parol bilan kiring va yangi parol qo'ying. **Keyin albatta** `RESET_ADMIN_PASSWORD=false` qilib, yana `up -d` bajaring.

Demo akkauntlarning paroli yo'q: ular "Demo sifatida kirish" tugmasi bilan kiradi.

## 11. Email: ro'yxatdan o'tish kodi va parolni tiklash (Gmail, bepul)

Saytda ro'yxatdan o'tgan bemor emailiga **6 xonali kod** boradi va kodni kiritmaguncha akkaunt ishlamaydi (o'ylab topilgan yoki birovning emaili bilan ro'yxatdan o'tib bo'lmaydi). Email sozlanmaguncha saytda **"Onlayn ro'yxatdan o'tish vaqtincha yopiq"** yozuvi turadi, admin bosh sahifasida esa "Email sozlanmagan" eslatmasi chiqadi.

**16.9 dan boshlab email saytning o'zida sozlanadi** (`.env` ni tahrirlash va saytni qayta ishga tushirish shart emas):

1. Gmail akkauntingizda (masalan, `baxamed.klinika@gmail.com`) **2 bosqichli tasdiqlashni** yoqing: <https://myaccount.google.com/security>.
2. <https://myaccount.google.com/apppasswords> sahifasini oching → nom: `BaxaMed` → **Create**. 16 harfli parol chiqadi (masalan `abcd efgh ijkl mnop`). Bu oddiy Gmail parolingiz emas.
3. Saytga admin bo'lib kiring → **Tizim → Email (pochta)**. "Gmail" tugmasi tanlangan bo'ladi (server `smtp.gmail.com`, port 587, STARTTLS).
4. **Login**: Gmail manzilingiz, **Ilova paroli**: 2-qadamdagi 16 belgi (probellar bo'lsa ham bo'ladi).
5. **"Sinov xati yuborish"** ni bosing. Xato bo'lsa, sababi oddiy tilda chiqadi (masalan, "16 belgili ilova paroli kerak" yoki "serverga ulanib bo'lmadi"), "Server javobi" ichida Gmail'ning o'z javobi.
6. Sinov xati kelsa (kelmasa, "Spam" papkasini ko'ring), **"Saqlash"** ni bosing. Shu zahoti ro'yxatdan o'tish ochiladi.

Parol bazada shifrlangan holda saqlanadi (kalit `JWT_SECRET` dan olinadi: uni almashtirsangiz, ilova parolini qaytadan kiritasiz). Admin panelidagi sozlama `.env` dagidan ustun turadi; **".env sozlamasiga qaytarish"** tugmasi uni o'chiradi.

Keyinchalik xat yuborilmay qolsa (masalan, Google ilova parolini bekor qilsa): ro'yxatdan o'tayotgan bemor "Tasdiqlash kodini yuborib bo'lmadi" xabarini ko'radi ("kod yubordik" deb kutib qolmaydi), admin esa sababini **Tizim → Email** va **Tizim → Xatolar** da ko'radi (Telegram ulangan bo'lsa, xabar ham keladi).

Eski usul ham ishlaydi: `.env` da `MAIL_ENABLED=true`, `MAIL_HOST=smtp.gmail.com`, `MAIL_PORT=587`, `MAIL_USERNAME=...`, `MAIL_PASSWORD=...` (465-port uchun `MAIL_SSL=true`), keyin `docker compose -f docker-compose.prod.yml --profile tunnel up -d`.

Gmail kuniga 500 tagacha xat yuboradi. Portfolio uchun bu yetarli. Yandex yoki Mail.ru ham bo'ladi: sahifadagi tugmasini tanlang (465-port, SSL) va o'sha xizmatning "ilova paroli"ni kiriting.

## 12. Telegram bot (bepul)

Bot to'liq tugmalar bilan ishlaydi: buyruq yodlash shart emas. Telegram'dagi **Menyu** tugmasida ham buyruqlar ro'yxati bor. Har bir foydalanuvchi o'z rolining menyusini ko'radi:

| Kim | Botda nima qila oladi |
|---|---|
| **Bemor** | 🗓 Qabullarim (bir bosishda bekor qilish), ➕ Qabulga yozilish (mutaxassislik → shifokor → kun → vaqt), 🎫 Navbatim (talon raqami va oldingizda necha kishi borligi), 🧪 Tahlil natijalari, 🏥 Klinika manzili va xaritasi, 🌐 Til |
| **Shifokor** | 📅 Bugungi va 📆 ertangi jadval (kim keldi, kim kutmoqda); yangi qabul yozilganda xabar |
| **Registrator, kassir** | 📊 Bugungi holat: qabullar, kutayotganlar, yakunlanganlar, tushum (kassa ruxsati bo'lsa) |
| **Laborant** | 🧪 Tahlil navbati |
| **Omborchi** | 📦 Kam qolgan va muddati yaqinlashayotgan dorilar |
| **Admin** | 📊 Bugungi holat: tushum, yangi bemorlar, kutayotgan so'rovlar, ochiq xatolar; yangi so'rov, server xatosi va zaxira muammosi haqida darhol xabar |

Qabul haqidagi xabarlarda ham tugmalar bor: "Qabullarim", "Navbatim", bekor qilinganda esa "Boshqa vaqtga yozilish".

**Bot xavfsizligi:**
- Bot faqat shaxsiy chatda ishlaydi, guruhda ishlamaydi.
- Ulanmagan chat faqat klinika ma'lumotini ko'radi.
- Saytdagi barcha qoidalar botda ham amal qiladi: bekor qilish muddati, band vaqt, faqat o'z qabulini boshqarish mumkin.
- Bitta chat juda ko'p bossa, ortiqcha bosishlar e'tiborsiz qoldiriladi.
- Tahlil fayllari Telegram'ga yuborilmaydi: ular saytda, parol bilan ochiladi.

### Ulash

1. Telegram'da **@BotFather** ni oching → `/newbot`.
   - Nomi: `BaxaMed klinikasi`.
   - Foydalanuvchi nomi `bot` bilan tugashi kerak, masalan `baxamed_klinika_bot`.
2. BotFather token beradi (masalan `7412345678:AAH...`). `.env` ga yozing:
   ```
   TELEGRAM_BOT_TOKEN=7412345678:AAH...
   ```
3. `powershell -ExecutionPolicy Bypass -File deploy\deploy.ps1` buyrug'ini bajaring (yoki `docker compose -f docker-compose.prod.yml --profile tunnel up -d`).
4. Tekshiring: `docker compose -f docker-compose.prod.yml logs api | findstr Telegram`. Unda `Telegram bot ishga tushdi: @baxamed_klinika_bot` chiqishi kerak.
5. Saytda **Profil → Telegram → "Ulash"** tugmasini bosing. Telegram ochiladi, u yerda **Start** ni bosing va menyu chiqadi.

Ixtiyoriy: BotFather'da `/setuserpic` buyrug'i bilan botga rasm, `/setdescription` buyrug'i bilan esa qisqa tavsif qo'yish mumkin. Masalan: "BaxaMed klinikasi: qabulga yozilish, navbat va tahlil natijalari".

Token parol kabi maxfiy: uni hech kimga bermang va GitHub'ga yuklamang (`.env` `.gitignore` da).

## 13. Kassir va omborchi

Admin **Akkauntlar** sahifasida "Kassirlar" va "Omborchilar" tablaridan yangi xodim qo'shadi:
- **Kassir** faqat kassa bilan ishlaydi: hisob, to'lov, qaytarish, smena. Bugungi qabullar ro'yxatini ko'radi, lekin bemorni yoza olmaydi va tibbiy kartani ko'rmaydi.
- **Omborchi** faqat ombor bilan ishlaydi: kirim, chiqim, hisobdan chiqarish, buyurtma ro'yxati.

Ikkalasiga ham admin xohlasa "Hisobot" ruxsatini berishi mumkin. Demo kirishda ikkalasi uchun ham tugma bor.

## 14. Avtomatik tekshiruv (GitHub Actions)

Loyihani GitHub'ga yuklaganingizda har bir `git push` dan keyin GitHub o'zi tekshiradi:
- **Backend:** yig'ish va barcha testlar, haqiqiy PostgreSQL bilan.
- **Frontend:** lint, build, brauzer testlari va qulaylik (axe) tekshiruvi.

Natija repozitoriyaning **Actions** bo'limida ko'rinadi: yashil belgi hammasi joyida, qizil esa xato borligini bildiradi. Xatoli versiyani saytga o'rnatmang.

Workflow fayllari:
- Har bir papka alohida repozitoriya bo'lsa: `klinika-backend/.github/workflows/ci.yml` va `klinika-frontend/.github/workflows/ci.yml`. Ular tayyor.
- Ikkala papka bitta repozitoriyada bo'lsa: `klinika-backend/deploy/ci-monorepo.yml` ni repozitoriya ildiziga `.github/workflows/ci.yml` nomi bilan ko'chiring.

**Hech qachon** sababsiz `down -v` bajarmang: `-v` production bazasi va fayllarini o'chiradi.

Zaxira nusxalar `klinika-backend\backups` papkasida (har kuni 02:30, kompyuter yoniq bo'lsa). Ularni vaqti-vaqti bilan boshqa diskka yoki flesh-xotiraga ko'chiring.
