# Klinika — frontend (React + Vite)

BaxaMed klinikasi uchun veb-interfeys: shifokorni tanlash, bo'sh vaqtga yozilish, shifokor va admin panellari.
Backend: `klinika-backend` (Spring Boot).

**Stek:** React 18, React Router 6, Vite 5, oddiy CSS (kutubxonasiz dizayn tizimi), Fetch API.

## Ishga tushirish

Kerak: Node.js 20 yoki undan yangi (22 LTS tavsiya qilinadi; 18.16 da ESLint ishlamaydi), ishlab turgan backend (`http://localhost:8080`).

```bash
npm install
npm run dev
```

So'ng oching: http://localhost:5173

Vite `/api` so'rovlarini avtomatik `http://localhost:8080` ga yo'naltiradi (`vite.config.js`),
shuning uchun alohida sozlash kerak emas.

## Sahifalar

| Kim       | Sahifa                                  | Manzil                 |
|-----------|-----------------------------------------|------------------------|
| Hamma     | Bosh sahifa, mutaxassisliklar           | `/`                    |
| Hamma     | Shifokorlar (qidiruv, filtr, sahifalash) | `/doctors`            |
| Hamma     | Shifokor profili va qabulga yozilish    | `/doctors/:id`         |
| Hamma     | Kirish, ro'yxatdan o'tish               | `/login`, `/register`  |
| Bemor     | Mening qabullarim, bekor qilish         | `/my/appointments`     |
| Shifokor  | Bugungi va haftalik qabullar            | `/doctor`              |
| Shifokor  | Ish jadvali                             | `/doctor/schedule`     |
| Admin     | Barcha qabullar (filtrlar)              | `/admin/appointments`  |
| Admin     | Shifokorlarni boshqarish                | `/admin/doctors`       |
| Admin     | Mutaxassisliklar                        | `/admin/specialties`   |

## Tuzilishi

```
src/
  api/          client.js (token, xatolar), endpoints.js (har bir endpoint uchun funksiya)
  auth/         AuthContext (kirgan foydalanuvchi), RequireRole (rolga qarab himoya)
  components/   Layout, Modal, Field, Pagination va boshqa umumiy qismlar
  hooks/        useLoad (yuklash, xato, qayta yuklash)
  pages/        sahifalar: umumiy, patient/, doctor/, admin/
  utils/        sana formatlash, holat nomlari
  index.css     dizayn tizimi (ranglar, shrift, komponent uslublari)
```

## Ikki til (o'zbek, rus)

`src/i18n/`: `t("O'zbekcha matn")` funksiyasi. Kalit sifatida o'zbekcha matnning o'zi ishlatiladi, ruscha tarjimasi
`ru.js` lug'atida. Tarjimasi yo'q matn o'zbekcha ko'rsatiladi, shuning uchun ekranda hech qachon "kalit" chiqmaydi.
Hozir bemor ko'radigan sahifalar tarjima qilingan; shifokor, registrator va admin panellari o'zbek tilida.

## Texnik qarorlar

- **Token** `localStorage` da saqlanadi. Sahifa yangilanganda `/api/me` orqali foydalanuvchi qayta olinadi.
  Server 401 qaytarsa (token eskirgan), foydalanuvchi avtomatik tizimdan chiqariladi.
- **Rollar bo'yicha himoya** `RequireRole` komponentida. Bu faqat qulaylik uchun: haqiqiy tekshiruv backendda.
- **Filtrlar URL'da saqlanadi** (`/doctors?specialtyId=2&q=Karimov`), shuning uchun havolani ulashish mumkin.
- **Vaqt.** Backend vaqtni klinika vaqti bo'yicha matn ko'rinishida beradi (`2026-11-10T10:00:00`),
  frontend uni vaqt zonasiga aylantirmasdan ko'rsatadi.
- **Xatolar** backenddagi yagona formatdan olinadi: umumiy xabar `Alert` da, maydon xatolari har bir input ostida.

## Production uchun yig'ish

```bash
npm run build   # natija: dist/ papkasi
```

## 6-bosqich: bo'limlar, so'rovlar, paketlar, promo-kodlar, CRM, ma'lumotnomalar (migratsiya V12)

**Eslatma: backend Docker'da hali to'liq ishga tushirib tekshirilmagan** (faqat sintaksis tekshirilgan). `docker compose up --build` va `mvn test` natijalarini (V8–V12 migratsiyalari) tekshirish kerak.

- **Shifokor jadvali va ta'tili faqat administrator orqali**: shifokor `/doctor/schedule` sahifasida so'rov yuboradi (`/api/doctor/requests`), administrator `/admin/requests` sahifasida tasdiqlaydi yoki sabab bilan rad etadi. Ta'tilga faol qabullar to'g'ri kelsa, tasdiqlashda ularni bekor qilish tanlanadi. Qaror shifokorga xabar bo'lib boradi. Shifokor uchun to'g'ridan-to'g'ri o'zgartirish endpointlari olib tashlangan.
- **Bo'limlar va yo'llanma**: `departments` (4 ta boshlang'ich), mutaxassislik bo'limga biriktiriladi. Shifokor qabuldan "Yana → Boshqa shifokorga yo'llanma" beradi; holati (OPEN/BOOKED) bemor keyinroq shu mutaxassislikka yozilganini hisobga olib o'qish paytida aniqlanadi. Bemor "Tibbiy karta → Umumiy"da ko'radi, registrator CRM sahifasida yozilmaganlarni ko'radi.
- **Xizmat paketlari**: admin katalog yaratadi, registrator sotadi (ochiq smena kerak), hisob ochilganda "Paketdan yozish". Paketdan to'lov `PACKAGE` usuli bilan yoziladi (kassaga pul tushmaydi, shifokor ish haqiga ta'sir qilmaydi); paket sotuvi `package_payments`da va smena hisobotida. Qaytarish ishlatilmagan ulushga mutanosib.
- **Promo-kodlar va do'st chaqirish**: foiz/qat'iy summa, chegara, muddat, limit, "bemor bitta marta". Har bir bemorda taklif kodi; taklif qilingan bemor birinchi hisobni to'lasa, ikkalasiga shaxsiy kupon (`app.referral.percent` = 10, `max-discount` = 100000, `valid-days` = 90) beriladi. Ro'yxatdan o'tishda `?ref=KOD` yoki kod maydoni.
- **CRM** (`/reception/crm`): qayta qabulga kelishi kerak, uzoq kelmagan, kelmay qolgan, qarzdor, tug'ilgan kun, yangi bemorlar; aloqa tarixi, Telegram xabar (bemor Telegramni ulagan bo'lsa).
- **Ma'lumotnomalar**: kasallik varaqasi, qabulda bo'lganlik, sog'lomlik, boshqa. PDF (A5) QR-kod bilan; `/verify/:token` ommaviy sahifada ism yashirin ko'rinadi, tashxis ko'rsatilmaydi. Tashxis hujjatga faqat shifokor belgilasa yoziladi.
- **Sog'liq profili**: qon guruhi, bo'y/vazn, allergiya, surunkali kasalliklar, doimiy dorilar. Bemor (va oila a'zosi) to'ldiradi, shifokor ham tahrirlaydi; allergiya/surunkali kasalliklar shifokor kartasida qizil ogohlantirish bo'lib chiqadi.
- **Osonlashtirilgan interfeys**: shifokorda "Keyingi bemor" kartasi va har bir qabulda bitta asosiy tugma + "Yana" menyusi; bemor uchun "Mening salomatligim" (profil, yo'llanma, paketlar, tarix lentasi, taklif kodi); admin va registratura menyusi "Yana" ro'yxatiga guruhlangan, "So'rovlar" yonida kutilayotganlar soni.

Yangi sozlamalar: `app.referral.percent`, `app.referral.max-discount`, `app.referral.valid-days`.

Cheklovlar: bemor paketlarni faqat ko'radi (sotib olish registratorda); online to'lov va SMS hali yo'q; paket daromadi ishlatilganda hisobga olinadi.

### 6.1: muammoni tez aniqlash

- `http://localhost:8080/api/version` `{"version":"6.1","schema":12}` qaytarishi kerak. Boshqa javob yoki 404 bo'lsa, eski backend ishlayapti: `docker compose down`, keyin `docker compose build --no-cache backend` va `docker compose up`.
- Frontend backend eski bo'lsa yoki ishlamasa, har sahifa tepasida qizil ogohlantirish ko'rsatadi.
- Ma'lumotnomadagi QR-kod endi faqat `zxing-core` bilan yasaladi (AWT/ImageIO kerak emas).

## 7-bosqich: rahbar hisoboti, tezlik va xavfsizlik (migratsiya V13)

**Rahbar hisoboti** (`/admin/management`, admin uchun bosh sahifa; `GET /api/admin/reports/management?from&to`, Excel: `/management/export`):
- 9 ta asosiy ko'rsatkich, har biri o'tgan teng davr bilan taqqoslanadi (▲/▼, yaxshi o'zgarish yashil, yomoni qizil): kassa tushumi, o'tkazilgan qabullar, yangi bemorlar, o'rtacha chek, qaytib kelganlar ulushi, kelmaganlar, bekor qilinganlar, o'rtacha baho, qarz.
- Oddiy tilda yozilgan xulosalar (tushum o'sdi/kamaydi, eng ko'p tushum keltirgan shifokor, ko'p bemori kelmaydigan shifokor, eng band soat, qarz, promo chegirmalari, paketlar, CRM natijasi).
- 12 oylik dinamika, bo'limlar ulushi, saralanadigan shifokorlar jadvali (tushum, o'rtacha chek, kelmaganlar %, qaytganlar %, baho), pul qayerdan keldi, paket/promo/taklif samarasi, CRM konversiyasi, kun va soat bo'yicha bandlik xaritasi.
- "Kassa tushumi" = haqiqiy pul (naqd/karta/o'tkazma + paket sotuvi, qaytarishlar ayrilgan). Paket hisobidan yopilgan xizmatlar kassaga qayta qo'shilmaydi.
- Natija 2 daqiqa Redis'da keshlanadi. 36 ming qabulli bazada bir yillik hisobot taxminan 0,25 s da tayyor bo'ladi.

**Tezlik:**
- V13: davr hisobotlari, CRM, paketlar, promo, ombor va shifokor ekranlari uchun 19 ta indeks (EXPLAIN bilan tekshirilgan; oylik hisobot 0,7 ms, index-only scan). Standart mutaxassisliklar bo'limlarga biriktirildi.
- Hibernate `default_batch_fetch_size: 50`: bog'liq obyektlar bittadan emas, 50 tadan yuklanadi (N+1 yo'q). Ro'yxatlar avvaldan sahifalangan yoki cheklangan; ochiq yo'llanmalar ro'yxatiga ham limit qo'shildi.
- Moliya hisobotidagi shifokorlar kesimi ichma-ich so'rovlardan bitta guruhlangan so'rovga o'tkazildi (98 ms → 31 ms).
- JSON javoblar gzip bilan siqiladi; bazaga ulanish havzasi 20 ta, ulanish kutish 5 s.
- Frontend: har bir sahifa alohida fayl (code-splitting), React alohida keshlanadigan bo'lak, rus lug'ati faqat rus tilida yuklanadi, shrift saytning o'zidan (Google Fonts'siz). Birinchi ochilishdagi JS: 456 KB → 224 KB (gzip 131 KB → 72 KB).

**Xavfsizlik:**
- So'rovlar chastotasi cheklovi: bitta IP'dan daqiqasiga 300 ta so'rov, kirish/ro'yxatdan o'tish/ma'lumotnoma tekshirish uchun 20 ta (`429` + `Retry-After`). Redis'da, Redis ishlamasa xotirada. Sozlash: `RATE_LIMIT_*`.
- API javoblarida `Content-Security-Policy: default-src 'none'`, `Referrer-Policy: no-referrer`, `X-Frame-Options: DENY`, `nosniff`; xato javoblarida stack trace yo'q.
- `APP_ENV=production` bo'lsa, standart JWT kaliti, admin paroli, baza paroli yoki ochiq Swagger bilan ilova ishga tushmaydi (`SWAGGER_ENABLED=false`).
- Nginx orqasida haqiqiy mijoz IP'si olinadi (`FORWARD_HEADERS=native`, faqat ichki tarmoq proksisiga ishoniladi).
- Frontend: kirishdan keyin faqat saytning o'z sahifasiga qaytariladi (tashqi manzilga yo'naltirish yo'q). Vite 6.4.5 va React Router 6.30.6 bilan npm audit'dagi yuqori darajali zaifliklar yopildi.

**Production ko'rinishi:** `docker compose --profile web up --build` → http://localhost:8088. Nginx: gzip, `/assets` 1 yil keshlanadi, `index.html` keshlanmaydi, CSP va boshqa xavfsizlik sarlavhalari, `/api` backendga proksi.

**Yuklama sinovi:** `loadtest/k6-load.js` (mehmonlar, bemorlar, admin bir vaqtda; o'tish shartlari ichida). Qo'llanma: `loadtest/README.md`.

Testlar: `Stage7IntegrationTest` (rahbar hisoboti haqiqiy bazada), `RateLimitFilterTest`, `StartupSafetyCheckTest`.
`/api/version` endi `{"version":"7.0","schema":13}` qaytaradi.

## 8-bosqich: uch tilli sayt — o'zbek, rus, ingliz (migratsiya V14)

**Frontend (hamma rollar: bemor, shifokor, registrator, laborant, admin):**
- Menyudagi O'z / Ру / En tugmasi. Til shu qurilmada eslab qolinadi; kirgan foydalanuvchida profilga ham yoziladi (email va Telegram xabarlari shu tilda keladi).
- Hamma ekran matnlari `t()` orqali (1184 kalit). Lug'atlar: `src/i18n/ru.js`, `src/i18n/en.js`; kalit — o'zbekcha matnning o'zi. Tarjimasi yo'q matn o'zbekcha chiqadi, hech qachon bo'sh yoki kalit ko'rinishida chiqmaydi.
- Lug'at faqat tanlangan tilda yuklanadi (gzip bilan ~22–26 KB). O'zbek tilida qo'shimcha yuklama yo'q.
- Til almashganda sahifa qayta yuklanadi: holat nomlari kabi modul darajasidagi matnlar ham to'g'ri tilda bo'ladi.
- Sana, oy, hafta kuni, yosh va tajriba har tilning qoidasi bo'yicha. Ruscha va inglizcha son bilan kelishish (`plural`).
- Boshlang'ich mutaxassislik va bo'lim nomlari tarjima qilinadi. Admin qo'shgan nomlar qanday yozilgan bo'lsa, shunday chiqadi.
- Tablar telefonda suriladi, ruscha menyu 1024–1440 px da sig'adi (tekshirilgan).

**Backend:**
- So'rov tili `Accept-Language` sarlavhasidan olinadi (frontend uni har so'rovda yuboradi).
- Xato xabarlari (254 ta, shu jumladan o'zgaruvchi qismli shablonlar) `GlobalExceptionHandler`da tarjima qilinadi: `resources/i18n/messages.json`. Kodda xabarlar avvalgidek o'zbekcha yoziladi.
- Email va Telegram xabarlari (qabul, eslatma, kutish ro'yxati, tahlil, qayta qabul, yo'llanma, dori eslatmasi, so'rov qarori, bot javoblari) foydalanuvchining tilida.
- Chek va retsept PDF'lari so'rov tilida; ma'lumotnoma tanlangan tilda (matni ham, PDF sarlavhalari ham; `certificates.lang`).
- Rahbar hisobotidagi ko'rsatkich nomlari va xulosalar so'rov tilida (keshda til bo'yicha alohida); CRM izohlari va CSV sarlavhalari ham shunday.
- V14: `users.lang` endi `uz`, `ru` yoki `en`; `certificates.lang`.

**Yangi matn qo'shganda:** frontendda `t("O'zbekcha matn")` yozing va `ru.js` / `en.js` ga tarjimasini qo'shing. Backendda xabarni o'zbekcha yozing va `messages.json` ga qo'shing (o'zgaruvchi qism `{}`).

Testlar: `I18nTest` (lug'at, shablonlar, `Accept-Language`, bildirishnoma sanalari). `/api/version` endi `{"version":"8.0","schema":14}`.

## 9-bosqich: xavfsizlik, ruxsatlar, jurnal, jonli yangilanish, bemor portali

**Kirish:**
- Token faqat xotirada (localStorage'da emas). Sahifa ochilganda va token tugaganda `api/client.js` HttpOnly cookie orqali yangilaydi: bir vaqtda kelgan 401'lar bitta yangilashni kutadi, 409 bo'lsa qayta urinadi.
- Kirish sahifasida "Meni eslab qol", "Parolni unutdingizmi?" va 2FA kodi bosqichi.
- `/forgot-password` va `/reset-password/:token` sahifalari.
- Parol talablari yozayotganda ko'rsatiladi (`PasswordHint`).

**Profil → Xavfsizlik:**
- Parolni almashtirish.
- Ikki bosqichli kirish: QR-kod, zaxira kodlar (nusxa olish yoki faylga saqlash).
- Faol seanslar va "Barcha qurilmalardan chiqish".
- 2FA yoqilmagan administratorga yuqorida eslatma chiqadi.

**Profil → Telefon kalendari** (bemor va shifokor): Google Kalendar yoki Apple/Outlook (webcal) obunasi, havolani yangilash yoki o'chirish.

**Ruxsatlar:**
- Menyu bandlari va tugmalar `can(user, 'CASH')` bilan ko'rsatiladi.
- Sahifalar `RequireRole` (`perm` / `need`) bilan himoyalangan.
- "Hisobot" ruxsati berilgan xodimda menyuda "Hisobot" paydo bo'ladi.
- Admin "Akkauntlar" sahifasida:
  - registrator, laborant, shifokor va adminlar ro'yxati, 2FA holati;
  - "Ruxsatlar" oynasi;
  - 2FA'ni o'chirish va barcha seanslarni yopish.

**Audit jurnali:** guruh/amal/kim/rol/sana filtrlari, tezkor filtrlar (xavfsizlik, muvaffaqiyatsiz kirishlar...), IP ustuni, Excel'ga eksport.

**Jonli yangilanish:**
- `src/live/live.js`: bitta umumiy SSE ulanish, `fetch` orqali, chunki EventSource token yubora olmaydi. Uzilsa, 1→30 soniyalik oraliq bilan qayta ulanadi va tab ochilganda darhol ulanadi.
- `useLive('appointments', reload)` hooki.
- Ishlatilgan joylari: Registratura, Kassa, Shifokor qabullari, Laboratoriya, Ombor (30 soniyalik so'rov o'rniga), So'rovlar va ularning soni, Qabullar, bemorning qabullari va natijalari, suhbat oynasi.

**Navbat ekrani (`/queue`):**
- Yangi chaqiriqda ovoz chiqadi va raqam, xona aytiladi. Brauzer qoidasi bo'yicha avval bir marta "Ovozni yoqish" bosiladi.
- Ekran o'chib qolmaydi (Wake Lock).
- Qavatlar uchun: `/queue?rooms=201,202`.

**Bemor:**
- "Tibbiy karta" sahifalarida "Tibbiy ko'chirma (PDF)" tugmasi: kim uchun, davr, fayllarni qo'shish.
- Qabullarda "Kalendarga": Google yoki `.ics`.

**Kod sifati:**
- `npm run lint`: ESLint 9, React hook qoidalari, JSX'ni tushunadigan "ishlatilmagan o'zgaruvchi" tekshiruvi. Hozir 0 ta xato.
- Rol nomlari bitta joyda (`ROLE_LABELS`).
- Telefonda keng jadvallar sahifani kengaytirib yubormaydi.

## 10-bosqich

- **Admin → Yana → Xizmatlar** (`/admin/services`):
  - xizmat yaratish va shifokorlarni belgilash;
  - nom, davomiylik, narx ("hamma shifokorga qo'yish" belgisi);
  - yashirish yoki o'chirish (ulanmagan bo'lsa).
- Shifokor "Xizmatlar" oynasida "Katalogdan qo'shish".
- **Ombor**:
  - mahsulotda sotish narxi, kirimda 1 birlik kirim narxi (jami summa ko'rinadi);
  - jadvalda "Narx" ustuni;
  - qoldiq qiymati (kirim va sotish narxida);
  - berish navbatida summa.
- **Shifokor → Qabullar → "Barcha qabullar"**: hamma qabullar sahifalab, bemor ismi, holat, sana filtri; tibbiy karta va hujjatlarni ochish.
- Bemor baho so'rovi "Qabullarim"ning ikkala tabida ko'rinadi.

## 11-bosqich: tezroq sahifalar va "Tizim" sahifasi

- **Avval ko'rsatish, keyin yangilash.** `useLoad(loader, deps, 'kalit')`: uchinchi argument berilsa, natija xotirada saqlanadi. Sahifaga qaytganda (yoki ilgari ko'rilgan filtr/sahifaga o'tganda) eski ma'lumot spinnersiz darhol chiqadi, yangisi orqada keladi va jimgina almashtiriladi. Asosiy ro'yxatlarda yoqilgan: shifokorlar, mutaxassisliklar, qabullar, registratura, kassa, ombor, laboratoriya, admin sahifalari, bemor kabineti.
  - Kesh faqat brauzer xotirasida (sahifa yangilansa tozalanadi), 10 daqiqadan eski yozuv ishlatilmaydi, 120 tagacha yozuv.
  - Foydalanuvchi chiqsa yoki boshqa akkaunt kirsa, kesh butunlay tozalanadi; token yangilanishi (refresh) keshni saqlaydi.
  - Kalit + `deps` bitta so'rovni aniqlaydi: loader ishlatadigan hamma o'zgaruvchi `deps` ichida bo'lishi shart. Har safar ochilishda baribir yangi so'rov yuboriladi.
- **Admin → Yana → Tizim** (`/admin/system`): oxirgi zaxira nusxa natijasi va tiklash sinovi, nusxalar ro'yxati va hajmi, "Hozir nusxa olish"; audit jurnali va arxivdagi yozuvlar soni, "Arxivlash". Tiklash buyruqlari sahifaning o'zida.
- Jurnalda yangi amal: "Zaxira nusxa so'raldi".
- Backend versiyasi kutilmoqda: **11.0 / schema 18**.

## 12-bosqich: katta fayllar bo'lindi (ishlash o'zgarmadi)

Sahifa va oynalar alohida fayllarga ajratildi, har bir fayl bitta ish qiladi:

| Avval | Endi |
|---|---|
| `pages/stock/StockPage.jsx` (489 qator) | `StockPage.jsx` (sahifa) + `StockDialogs.jsx` (oynalar) + `StockTabs.jsx` (yorliqlar) + `stockLabels.js` |
| `pages/profile/SecuritySection.jsx` (373) | `SecuritySection.jsx` + `SecurityDialogs.jsx` (parol, 2FA) + `SessionsList.jsx` |
| `pages/admin/AdminUsersPage.jsx` (361) | `AdminUsersPage.jsx` + `StaffForm.jsx` + `PermissionsDialog.jsx` |
| `pages/admin/AdminManagementPage.jsx` (290) | `AdminManagementPage.jsx` + `ManagementBlocks.jsx` (KPI, grafiklar, jadvallar) |
| `pages/doctor/RecordDialog.jsx` (311) | `RecordDialog.jsx` + `Icd10Field.jsx` |
| `api/endpoints.js` (355) | `api/endpoints/` ichida mavzular bo'yicha: `account`, `public`, `patient`, `doctor`, `reception`, `admin`, `forms`. `endpoints.js` ularni qayta eksport qiladi, shuning uchun importlar o'zgarmadi. |

Tekshiruv: eski va yangi build bir xil soxta API bilan ochilib, 99 ta holat (sahifalar, yorliqlar, 27 ta ochiq oyna, XKT-10 qidiruvi) matni solishtirildi — hammasi bir xil.

## 13-bosqich: barcha rollar bo'yicha tekshiruv va soddalashtirish

Har bir rol (mehmon, bemor, shifokor, registrator, laborant, admin) uchun 51 sahifa brauzerda ochilib, 343 tugma bosildi, 116 oyna tekshirildi. Backend javoblari Java DTO'laridan avtomatik yasalgan soxta ma'lumot edi. Frontend backendda yo'q birorta manzilga murojaat qilmadi.

**Tuzatilgan xatolar (sahifa yiqilardi):**
- Shifokor "Shablonlar" sahifasi: kamida bitta shablon bo'lsa ochilmasdi.
- Tibbiy kartada "Shablondan to'ldirish" bosilganda oyna yiqilardi.
- Shifokor ta'tillari ro'yxati (shifokor "Ish jadvali" va admin "Jadval" oynasi): birorta ta'til bo'lsa yiqilardi.
  Uchalasining sababi bitta: o'zgaruvchi `t` deb nomlangan va tarjima funksiyasi `t()` ni yopib qo'ygan. Endi ESLint bunga yo'l qo'ymaydi (`no-restricted-syntax`).
- Registraturada "12 kishi kutmoqda**false**": `t()` endi `false`/`null`ni bo'sh joy qiladi.
- "10 balldan" tarjima qilinmasdi.

**Soddalashtirildi:**
- Bemor "Mening qabullarim": avval qabullar, keyin tavsiyalar, kutish ro'yxati va so'rovnoma (ilgari qabullar eng pastda edi).
- So'rovnoma sarlavhasi savolning o'zi: "Klinikamizni do'stlaringizga tavsiya qilarmidingiz?".
- "Kutilmoqda" holati endi "Tasdiq kutilmoqda".
- "Shifokorga yozish" (qabulga yozilish bilan adashardi) endi "Shifokorga xabar".
- Do'st taklif qilish va kuponlar "Tibbiy karta"dan "Profil"ga ko'chdi.
- Shifokor: "Keyingi bemor" kartochkasidagi tugma ro'yxatdagi bilan bir xil ("Kartani to'ldirish" / "Tibbiy karta") va bemor kelmaguncha ko'rinmaydi.
- Shifokor: izohsiz qizil raqam o'rniga "N ta yangi xabar" tugmasi.
- Laborant: "Jadval kiritish" endi "Natijalarni kiritish".
- "NPS" endi "Tavsiya indeksi (NPS)" va oddiy izoh bilan.

## 14-bosqich: bemor va shifokor uchun soddaroq tibbiy karta

**Bemor — "Tibbiy karta"** (4 yorliq, endi hech narsa takrorlanmaydi):
- **Umumiy**: yuqorida allergiya; **"Hozir nima qilish kerak"** — bugun ichiladigan dorilar (vaqtlari bilan), topshirilmagan tahlillar, yo'llanmalar va qayta qabullar, har birida bitta tugma; **oxirgi tashrif** to'liq; sog'liq ma'lumotlari.
- **Tashriflar**: har bir qabul bitta qator (sana, shifokor, tashxis), bosilsa xulosa ochiladi. Eng yangisi ochiq turadi.
- **Tahlillar**: topshirilishi kerak bo'lganlar, ko'rsatkichlar jadvali va natija fayllari bir joyda.
- **Dorilar**: ichish eslatmalari.
- Dorilar endi jadval emas, bitta oddiy qator: "Paratsetamol — 500 mg · Kuniga 2 mahal · 5 kun · ovqatdan keyin" (telefonda ham o'qiladi).
- Hisoblar, cheklar va paketlar tibbiy kartadan **Profil**ga ko'chdi.

**Shifokor — qabul oynasi** (`RecordDialog`):
- Bitta keng oyna: chapda bemor haqida (yoshi, qon guruhi, allergiya, doimiy dorilar, oldingi 5 tashrif tashxisi va retsepti bilan), o'ngda yozuv.
- Dori uchun 5 maydon: nomi, doza, kuniga (1–6 mahal), necha kun, qanday ichish. "Kuniga" va "Necha kun" to'ldirilsa, bemorga eslatma o'zi yoqiladi (avval alohida "eslatma" maydonlari bor edi). Eski yozuvlardagi erkin matn saqlanadi va "Avval yozilgan" deb ko'rsatiladi.
- **"Oldingi retseptni takrorlash"** — surunkali bemorlar uchun bir bosish.
- Tahlil / qayta qabul, yo'llanma, ma'lumotnoma va to'liq tarix shu oynaning o'zidan ochiladi (ustma-ust oynalar: Esc faqat ustidagisini yopadi).
- **"Saqlash va qabulni tugatish"** — bitta bosishda. Ctrl + Enter: saqlash. Saqlanmagan o'zgarish bilan yopishda ogohlantiradi.
- Qabullar ro'yxatida har qatorda bitta asosiy tugma: "Tasdiqlash" → "Chaqirish" → "Qabulni boshlash" → "Tibbiy karta". "Kartasiz tugatish", "Bemor kelmadi" va boshqalar "Yana" ichida.

## 15-bosqich: xizmat paketlari olib tashlandi

- Registraturadagi "Paketlar" sahifasi, kassadagi "Paketdan yozish", bemor profilidagi "Mening paketlarim", ruxsatlardagi "Paket sotish" olib tashlandi.
- Admin "Paket va promo-kodlar" endi faqat **"Promo-kodlar"**.
- Rahbar hisobotida paket qatorlari yo'q.
- Eski to'lovlarda "Paket" usuli va audit jurnalidagi eski paket yozuvlari ko'rinishda qoladi.
- Backend kutilmoqda: **15.0 / schema 19**.

## 15.0.1: xavfsizlik yangilanishi

- `npm audit fix`: `cross-spawn` 7.1.2 ga yangilandi (critical; faqat ESLint ichida, brauzerga tushmaydi).
- `react-router` 6.x dagi moderate zaiflik (teskari chiziq orqali boshqa saytga yo'naltirish) tuzatilgan versiyasi faqat React Router 7 da, u Node 20+ talab qiladi. Ilovada yo'naltirish manzili faqat ichki holatdan olinadi va `safeInternalPath` bilan tekshiriladi: endi istalgan joydagi teskari chiziq va boshqaruv belgilari rad etiladi, ro'yxatdan o'tish sahifasi ham shu tekshiruvdan o'tadi. React Router 7 ga o'tish Node 22 o'rnatilgandan keyin qilinadi.

## 16-bosqich: baholash, mijozlar, laboratoriya, tizim, tarjima

- **Bemor:** "Mening qabullarim"da har bir tugagan qabul uchun bitta kartochka: shifokorga yulduzcha baho (+ izoh). Klinikani tavsiya qilish savoli faqat bir marta, birinchi qabuldan keyin chiqadi. "Keyinroq" tugmasi kartochkani yashiradi.
- **Registrator → Mijozlar:** 3 qadam (ro'yxat → bog'lanish → natija). Natija tugmalari: Gaplashildi / Javob bermadi / Qabulga yozildi / Rad etdi / Keyinroq bog'lanish. "Qabulga yozildi" shu yerning o'zida qabulga yozish oynasini ochadi va natijani o'zi saqlaydi. Natija yozilgan bemor ro'yxatdan chiqadi ("Bog'lanilganlarni ham ko'rsatish" belgisi bilan ko'rinadi).
- **Laborant:** qatorda ikkita tugma — "Natija kiritish" va "Fayl biriktirish" (alohida "Boshlash" yo'q: ochilganda o'zi "jarayonda" bo'ladi). Qidiruv. "Bajarilganlar"da natijani ko'rish va 24 soat ichida tuzatish.
- **Admin → Tizim:** "Hammasi joyida" yoki aniq muammo: oxirgi nusxa muvaffaqiyatsiz, 2 kundan eski yoki zaxira xizmati javob bermayapti — nima qilish kerakligi bilan.
- **Til:** xizmat nomlari, shifokor haqida matn, ombor izohlari kabi ma'lumotlar lug'atda bo'lsa tarjima qilinadi (`td()`), yangi matnlarning hammasi rus va ingliz tilida.

## 16.1: demo kirish va vaqtinchalik parol

- Kirish sahifasida test parollari endi ko'rsatilmaydi. O'rniga "Demo sifatida kirish" tugmalari (Bemor, Shifokor, Registrator, Laborant) bor: ular server demo yoqilganini aytsa chiqadi.
- Demo akkauntda tepada "Demo rejim" ogohlantirishi turadi. Profilda parol, 2FA, Telegram va ismni o'zgartirish yashirilgan.
- Admin → Foydalanuvchilar → "Vaqtinchalik parol": yangi parol bir marta ko'rsatiladi (nusxalash tugmasi bilan). Shu parol bilan kirgan foydalanuvchi o'z parolini qo'ymaguncha boshqa sahifalarni ocha olmaydi.

## 16.2: to'rtta demo, to'liq jurnal, oson zaxira nusxa

- Demo kirish tugmalari to'rtta akkauntga kiradi: Demo Bemor, Demo Shifokor, Demo Registrator, Demo Laborant.
- Jurnal: barcha amallar ko'rinadi. Alohida yozuvi bo'lmagan amallar so'rov yo'lidan oddiy nomga aylantiriladi (`pages/admin/auditRoutes.js`, 122 ta), uch tilda.
- Tizim: "Bazani yuklab olish" va "Yuklangan fayllarni yuklab olish (ZIP)" tugmalari, har bir nusxa yonida "Yuklab olish", tiklash buyruqlari aniq ko'rsatiladi.

## 16.3: demo va haqiqiy klinika ajratildi, parolni tiklash
- Admin hisobot, statistika, maosh, NPS va jurnal sahifalarida "Haqiqiy klinika | Demo" almashtirgichi bor (`components/WorldSwitch.jsx`, `utils/reportWorld.js`).
- "Parolni unutdim" sahifasi server yoqilgan yo'llarni ko'rsatadi: email yoki Telegram havolasi, har doim esa "Klinika orqali tiklash".
- Qabulxonada "Bemor paroli" tugmasi bemorga vaqtinchalik parol beradi (`TempPasswordDialog` umumiy komponent).
- Internetdagi saytda backend ishlamasa, mehmonga oddiy xabar chiqadi; texnik buyruqlar "Administrator uchun" ichida yig'ilgan.
- Demo akkaunt uchun navbat ekrani 10 soniyada yangilanadi (SSE o'rniga).

## 16.4: bemor kartasi va oila a'zolari registraturada
- "Bemorlar" bo'limi (`/patients`, `/patients/:id`) shifokor, registrator, laborant va admin menyusida. Kartada har bir oila a'zosi alohida tabda ochiladi.
- Registratura, laboratoriya va shifokor sahifalarida bemor ismi bosilsa, uning kartasi ochiladi (`components/PatientLink.jsx`).
- Qabulga yozishda "Kim uchun" tanlanadi: bemorning o'zi yoki oila a'zosi. Yangi oila a'zosi shu oynadan qo'shiladi (`components/FamilyMemberDialog.jsx`, Profil sahifasi bilan umumiy).

## 16.5: soddaroq ish joylari va yangi ko'rinish
- **Admin bosh sahifasi** (`/admin`, `pages/admin/AdminHomePage.jsx`): bugungi qabullar, tahlil navbati va so'rovlar soni, barcha bo'limlar uch guruhda. Menyuda faqat 5 ta asosiy band, qolgani "Yana" ichida. Laboratoriya admin uchun ham ochiq.
- **Registratura:** qabul qatorida faqat asosiy amallar qoldi ("Keldi", "Hisob"). Qolganlari "•••" menyusida (`components/MoreMenu.jsx`). "Bemor paroli" tugmasi bemor kartasiga ko'chdi.
- **Laboratoriya:** qidiruv doim ko'rinadi, navbatdagi buyurtmalar soni tab yonida turadi.
- **Bemor:** baholash so'rovi bir vaqtda bitta chiqadi.
- **Dizayn:** yengil fon nuri va shaffof sarlavha, menyuda faol band ostida chiziq, til almashtirgichda siljuvchi belgi, bosh sahifada yurak urishi chizig'i, admin plitkalari (`components/Icon.jsx`).
- **Harakat:** sahifalar yumshoq paydo bo'ladi. Til almashganda sahifa avval so'nadi, keyin yangi tilda paydo bo'ladi (`LangContext.setLang` va `main.jsx`). `prefers-reduced-motion` yoqilgan bo'lsa, animatsiyalar o'chadi.

## 16.6: email kodi, yangi rollar, xatolar jurnali, brauzer testlari
- **Ro'yxatdan o'tish:**
  - Ro'yxatdan o'tgandan keyin `/verify-email` sahifasi ochiladi: 6 xonali kod kiritiladi, kod to'liq yozilishi bilan o'zi yuboriladi, qayta yuborish 60 soniyalik taymer bilan.
  - Email tasdiqlanmagan foydalanuvchi kirmoqchi bo'lsa, shu sahifaga yo'naltiriladi.
  - Email xizmati sozlanmagan bo'lsa, ro'yxatdan o'tish sahifasida "vaqtincha yopiq" yozuvi turadi.
- **Kassir va omborchi:** o'z menyusi va bosh sahifasi bor (kassa yoki ombor). Admin "Akkauntlar" sahifasida ularni yaratadi.
- **Xatolar jurnali:**
  - Brauzer xatolari serverga yuboriladi (`utils/errorReport.js`, `ErrorBoundary`).
  - Admin ularni "Tizim → Xatolar" bo'limida ko'radi. Ochiq xatolar soni admin bosh sahifasida ham chiqadi.
  - Yangi versiya o'rnatilgach eski sahifa o'zi bir marta yangilanadi.
- **Parolni tiklash:** havola eskirgan bo'lsa, sahifa buni darhol aytadi.
- **Brauzer testlari (Playwright, `e2e/`):** `npm run build && npm run test:e2e`, jami 32 ta test. Backend kerak emas: API javoblari `e2e/fixtures/api-samples.json` dan olinadi. Tekshiriladi:
  - ro'yxatdan o'tish va email kodi, kirish, parol tiklash;
  - registratura, kassir, omborchi, laborant va admin ishi;
  - har bir rol sahifalarida qulaylik (axe, WCAG 2.1 AA);
  - telefon o'lchami.
- **CI:** `.github/workflows/ci.yml`: lint, build va brauzer testlari.

## 16.7: 3D bosh sahifa
- **"Tirik zarralar" sahnasi** (`pages/home/particleScene.js`, Three.js): 14 000 ta nuqta (telefonda 6 500) navbatma-navbat yig'iladi:
  - klinika belgisi → uradigan yurak → aylanayotgan DNK → "BaxaMed" yozuvi → hujayra.
  - O'tishlar GPU'da hisoblanadi: girdob va har nuqtaning o'z kechikishi bilan.
  - Sichqoncha zarralarni itaradi, bosilganda zarb to'lqini chiqadi va keyingi shaklga o'tiladi.
  - Har bir shakl ostida qisqa, haqiqiy fakt chiqadi.
- **Sahifa elementlari:**
  - so'zlar birin-ketin ko'tariladigan sarlavha;
  - qorong'i qism ustida shaffof sarlavha paneli;
  - sanab chiqadigan raqamlar (tajriba yili, yo'nalish va shifokorlar soni API'dan);
  - sichqoncha ortidan 3D og'adigan mutaxassislik kartalari;
  - aylantirganda paydo bo'ladigan bo'limlar (`hooks/useReveal.js`).
- **Ishlash tezligi:**
  - Three.js faqat bosh sahifada, alohida faylda yuklanadi (~119 KB gzip).
  - Sahna ko'rinmay qolganda to'xtaydi.
  - WebGL bo'lmasa, CSS fon qoladi.
  - `prefers-reduced-motion` yoqilgan bo'lsa, bitta tinch kadr chiziladi.

## 16.8: tuzatishlar va telefon ekrani
- **Muhim xato tuzatildi:** oynalarda (shifokorning qabul oynasi va boshqalarda) faqat bitta harf yozilardi.
  - Sababi: `Modal` har bir renderda fokusni o'ziga tortib olardi (effekt `onClose` ga bog'liq edi).
  - Endi `onClose` ref'da saqlanadi va fokus faqat oyna ochilganda bir marta beriladi.
  - Shu xatoni ushlaydigan test qo'shildi: `e2e/dialogs.spec.js`.
- **Ruxsatsiz bosh sahifa:** agar xodimning o'z bosh sahifasiga ruxsati olib qo'yilsa (masalan, kassirdan "Kassa"), sahifa o'ziga cheksiz yo'naltirilib bo'sh qolardi. Endi "Bu bo'limga ruxsat yo'q" tushuntirishi chiqadi.
- **Telefon ekrani:** barcha 45 ta sahifa va ulardagi barcha oynalar 390 px kenglikda avtomatik tekshirildi. Tuzatilganlar:
  - statistika bloklari bosh sahifa bilan bir xil klass nomi tufayli buzilgan edi (`.stats-grid` → `.home-stats`);
  - ta'til formasidagi sana maydonlari ekrandan chiqib ketardi;
  - laboratoriya natijalari jadvali telefonda kartochkalarga aylandi;
  - maydonlar uchun umumiy himoya (`min-width: 0`) qo'shildi.
- **Kalendar** (telefon kalendariga obuna va .ics fayl) tekshirildi: fayl RFC 5545 bo'yicha to'g'ri (`icalendar` kutubxonasi bilan o'qib ko'rildi). Bu xususiyat qoldirildi.
- **Frontend va backend mosligi:** frontenddagi barcha 248 ta API chaqiruvi backenddagi manzillar bilan solishtirildi, hammasi mos keldi.

## 16.9: ro'yxatdan o'tish, email sozlamasi, shifokor rasmi
- **Admin → Tizim → Email:** Gmail, Yandex va Mail.ru tugmalari bor, Gmail ilova parolini olish yo'riqnomasi ham.
  - "Sinov xati yuborish" xatoni oddiy tilda tushuntiradi, "Server javobi" ichida pochta serverining o'z javobi turadi.
  - "Saqlash" bosilgach sozlama darhol ishlaydi. Holat belgisi: Ishlayapti, Xato yoki O'chiq.
  - Email sozlanmagan bo'lsa, admin bosh sahifasida eslatma chiqadi.
- **Ro'yxatdan o'tish:**
  - Band email bo'lsa, xabar maydon ostida chiqadi va yonida "Shu email bilan kirish" va "Parolni unutdingizmi?" havolalari bo'ladi.
  - Zaif parol va noto'g'ri taklif kodi o'z maydoni ostida ko'rsatiladi.
  - Pochta serveri ishlamasa, aniq xabar chiqadi va "kod yubordik" deyilmaydi.
- **Tasdiqlanmagan email bilan kirish:** kod sahifasi yangi kodni o'zi so'raydi va natijasini aytadi. Kod yaqinda yuborilgan bo'lsa, buni ham aytadi.
- **Shifokor rasmi:** admin formasida "Rasm yuklash" tugmasi bor.
  - Brauzer rasmni kvadrat 600x600 JPEG qilib kichraytiradi. Tik rasmda yuqori qismi olinadi, EXIF ma'lumotlari serverga bormaydi.
  - Rasm ochilmasa, uning o'rnida ism bosh harflari ko'rinadi.
- **Do'stni taklif qilish:** profilda taklif havolasini nusxalash va ulashish mumkin (`/register?ref=KOD`).
- **Navbat ekrani:** jonli oqimdan tashqari har 30 soniyada holat qayta so'raladi, shuning uchun proksi oqimni ushlab qolsa ham ekran eskirmaydi.
- **Testlar:** `e2e/v169.spec.js` (11 ta), hammasi bo'lib 54 ta brauzer testi. Soxta backend versiyasi endi sayt kutgan versiyadan olinadi.

## 16.10: doim ochiq ro'yxatdan o'tish, ma'lumotnomalar, qurilmalar, tiniq 3D
- **Ro'yxatdan o'tish** "vaqtincha yopiq" bo'lmaydi; kod yuborilmasa, "Akkaunt faollashtirildi" sahifasi chiqadi.
- **Bemor → Tibbiy karta → Ma'lumotnomalar:** har bir ma'lumotnoma QR-kodi bilan (`qrcode`, kerak bo'lganda yuklanadi), PDF va tekshiruv sahifasi.
- **Dorilar:** vaqtni bosib "ichdim" deb belgilanadi (darhol ko'rinadi, serverda saqlanadi), "Ichilgan: X / Y doza".
- **Faol seanslar:** har bir qurilmani belgilab chiqarish, "Boshqa barcha qurilmalardan chiqish", shu qurilmadan chiqish va hammasidan chiqish.
- **3D bosh sahifa:** ekranning haqiqiy piksel zichligida (Retina, telefon 3x, 4K gacha) chiziladi, zarralar tiniq disk + nur, katta ekranda zarralar ko'proq, telefonda shakl sarlavhaga tegmaydi.
- **Testlar:** `e2e/v1610.spec.js`, jami 59 ta.

## 16.11: ma'lumotnoma kartasi, hisob-fakturalar, kalendar, XKT-10, laborant bekor qilishi
- **Ma'lumotnoma kartasi (`CertificateCard`):** tekshiruv sahifasida, bemor, shifokor va admin ro'yxatida bosilganda bir xil ko'rinish — holat rangi va belgisi (haqiqiy / hali boshlanmagan / muddati tugagan / bekor qilingan), amal qilish muddati chizig'i va qolgan kunlar, matn, QR, PDF va amallar. Tekshiruv sahifasi topilmasa nima qilishni aytadi.
- **Admin → Ma'lumotnomalar** (`/admin/certificates`): qidiruv, holat filtri, karta, PDF, sababi bilan bekor qilish.
- **Bemor → Tibbiy karta → To'lovlar** (`/my/payments`): jami to'langan, qarz, filtr, har bir hisobda to'lovlar tarixi (usul, kassir, qaytarishlar) va kvitansiya PDF. Profilda bo'lim doim ko'rinadi.
- **Kalendar:** profilda voqea namunasi va ulash bo'yicha qo'llanma (Android/Google, iPhone, Outlook).
- **XKT-10 maydoni:** o'zbek, rus, ingliz tilida qidiradi, ↑/↓/Enter bilan tanlanadi, "qidirilmoqda", "topilmadi" va xato holatlari ko'rinadi.
- **Laborant:** navbatda "Bekor qilish" (tayyor sabablar yoki o'z matni), "Bekor qilinganlar" yorlig'i; shifokor va bemor sababni ko'radi.
- **Testlar:** `e2e/v1611.spec.js`, jami 70 ta.

## 16.13-versiya: qat'iy ro'yxatdan o'tish

- `components/PhoneField.jsx`: `+998` o'zi qo'yiladi, raqam yozish davomida `+998 90 123 45 67` bo'lib guruhlanadi, harf kirmaydi.
- `utils/phone.js`: backend bilan bir xil qoidalar (`phoneError`, `nameError`); ro'yxatdan o'tish, registraturadagi yangi bemor va bemor profilida xato so'rov yuborilmasdan maydon ostida ko'rinadi.
- `e2e/v1613.spec.js`: 5 ta test.

## 16.12: admin bosh sahifasi, ruxsatlar, ma'lumotlar xavfsizligi, tashriflar, silliq animatsiyalar
- **Admin:** yuqori menyuda havolalar yo'q — hammasi bosh sahifada; har bir ichki sahifa tepasida yopishqoq "← Bosh sahifa" paneli va bo'lim yo'li. Logotip xodimni o'z ish sahifasiga olib boradi.
- **Ruxsatlar:** admin ruxsatni olsa, menyu va sahifalar darhol yangilanadi (jonli xabar yoki tab qayta ochilganda).
- **Fayl yuklash:** sudrab tashlash, bir nechta fayl, telefonda kamera, katta rasmlar avtomatik kichraytiriladi, har bir fayl holati.
- **CRM:** "Ertangi qabullar" va "Yozilmagan yangi akkauntlar", ro'yxatda qidiruv, bemor kartasiga havola, raqamni bosib qo'ng'iroq.
- **Tizim → Ma'lumotlar xavfsizligi:** uch qadam (avtomatik nusxa, bitta ZIP'ni yuklab olish, bazada nima saqlanayotgani), o'chirilgan fayllarni qaytarish. "Arxivlash" tugmasi yo'q.
- **Statistika → Sayt tashriflari:** bugun, hozir saytda, kunlik grafik, sahifalar, qurilmalar, qayerdan kelishgan.
- **Tezlik va silliqlik:** rolga kerakli sahifalar fonda oldindan yuklanadi; "›" bloklar silliq ochilib-yopiladi; oynalar yumshoq yopiladi; 3D sahna kuchsiz qurilmada o'zi yengillashadi va ko'rinmaganda to'xtaydi.
- **Xavfsizlik (nginx):** HSTS (faqat HTTPS'da), Cross-Origin-Opener-Policy, kengaytirilgan Permissions-Policy.
- **Testlar:** `e2e/v1612.spec.js`, jami 78 ta.
