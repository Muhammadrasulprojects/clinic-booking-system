# Klinika — shifokor qabuliga onlayn yozilish tizimi (backend)

Bemorlar shifokorni tanlab bo'sh vaqtga yoziladi, shifokorlar o'z jadvali va qabullarini boshqaradi,
admin shifokorlar va mutaxassisliklarni boshqaradi.

**Stek:** Java 21, Spring Boot 3, Spring Security (JWT), Spring Data JPA, PostgreSQL 16, Flyway,
Testcontainers, Docker, Swagger (OpenAPI).

## Arxitektura

```
React (Vite) SPA  ──REST/JSON + JWT──►  Spring Boot API  ──►  PostgreSQL
                                        ├─ Security filtri (JWT, rollar)
                                        ├─ Controller (REST endpointlar)
                                        ├─ Service (biznes logika)
                                        └─ Repository (Spring Data JPA)
```

Kod funksiya bo'yicha paketlarga bo'lingan: `auth`, `user`, `doctor`, `specialty`, `schedule`, `appointment`,
umumiy qismlar `common`, `config`, `security` da.

## Ishga tushirish

### 1-usul: hammasi Docker'da (eng oson)

```bash
docker compose up --build
```

### 2-usul: baza Docker'da, ilova IDE'dan (ishlab chiqish uchun qulay)

```bash
docker compose up -d db
mvn spring-boot:run
```

So'ng oching: **http://localhost:8080/swagger-ui.html**

Ilova yuborgan barcha xatlar (tasdiq, eslatma) lokal test pochtasida ko'rinadi: **http://localhost:8025** (Mailpit).
Ilovani IDE'dan ishga tushirsangiz, pochtani ham ko'taring: `docker compose up -d db mailpit`.

### Tayyor akkauntlar (faqat lokal muhit uchun)

| Rol    | Email                       | Parol        |
|--------|-----------------------------|--------------|
| Admin  | admin@klinika.uz            | Admin12345   |
| Registrator | registrator@klinika.uz | Reception12345 |
| Laborant | laborant@klinika.uz | Laborant12345 |
| Doctor | aziz.karimov@klinika.uz     | Doctor12345  |
| Doctor | malika.yusupova@klinika.uz  | Doctor12345  |
| Doctor | bobur.rahimov@klinika.uz    | Doctor12345  |

Bemor akkauntini `POST /api/auth/register` orqali yarating. Swagger'da `login` qilib, olingan tokenni
**Authorize** tugmasiga qo'ying.

## API

| Kim     | Metod va manzil                                  | Vazifasi                                   |
|---------|--------------------------------------------------|--------------------------------------------|
| Hamma   | `POST /api/auth/register`, `POST /api/auth/login` | Ro'yxatdan o'tish, kirish (JWT qaytadi)    |
| Hamma   | `GET /api/specialties`                           | Mutaxassisliklar                           |
| Hamma   | `GET /api/doctors?specialtyId=&q=&page=&size=`   | Shifokorlar (filtr, qidiruv, sahifalash)   |
| Hamma   | `GET /api/doctors/{id}`                          | Shifokor profili va ish kunlari            |
| Hamma   | `GET /api/doctors/{id}/slots?date=2026-11-12`    | Shu kundagi bo'sh vaqtlar                  |
| Kirgan  | `GET /api/me`, `PUT /api/me`                     | O'z profilini ko'rish va tahrirlash        |
| Bemor   | `POST /api/appointments`                         | Qabulga yozilish                           |
| Bemor   | `GET /api/appointments/my?scope=upcoming\|past`  | Mening qabullarim                          |
| Bemor   | `PATCH /api/appointments/{id}/cancel`            | Bekor qilish (kamida 2 soat oldin)         |
| Shifokor| `GET /api/doctor/appointments?from=&to=`         | Bugungi / haftalik qabullar                |
| Shifokor| `PATCH /api/doctor/appointments/{id}/confirm`    | Tasdiqlash                                 |
| Shifokor| `PATCH /api/doctor/appointments/{id}/complete`   | "O'tkazildi" deb belgilash                 |
| Shifokor| `PATCH /api/doctor/appointments/{id}/no-show`    | Bemor kelmadi                              |
| Shifokor| `GET/PUT /api/doctor/schedule`                   | Haftalik ish jadvali                       |
| Admin   | `GET/POST/PUT/DELETE /api/admin/doctors`         | Shifokorlarni boshqarish                   |
| Admin   | `POST/PUT/DELETE /api/admin/specialties`         | Mutaxassisliklarni boshqarish              |
| Admin   | `GET /api/admin/appointments?date=&doctorId=&status=` | Barcha qabullar, filtr bilan          |
| Hamma   | `GET /api/doctors/{id}/services`                 | Shifokor xizmatlari va narxlari            |
| Hamma   | `GET /api/queue/board`, `GET /api/queue/stream`  | Jonli navbat (SSE oqimi)                   |
| Registr.| `GET/POST /api/reception/patients`               | Bemorni qidirish, yangi bemor kartasi      |
| Registr.| `GET/POST /api/reception/appointments`           | Kunlik ro'yxat, bemor nomidan yozish       |
| Registr.| `PATCH /api/reception/appointments/{id}/check-in`| Bemor keldi: navbat raqami beriladi        |
| Shifokor| `PATCH /api/doctor/appointments/{id}/call`       | Bemorni xonaga chaqirish                   |
| Admin   | `GET/POST /api/admin/doctors/{id}/services`, `PUT /api/admin/services/{id}` | Xizmatlar va narxlar |
| Admin   | `POST /api/admin/users/receptionists`            | Registrator akkaunti                       |
| Shifokor| `GET/PUT /api/doctor/appointments/{id}/record`   | Tibbiy yozuv: shikoyat, tashxis, retsept   |
| Shifokor| `GET /api/doctor/appointments/{id}/record/pdf`   | Xulosa va retsept PDF                      |
| Shifokor| `GET /api/doctor/patients/{id}/records`          | Bemorning tibbiy tarixi                    |
| Shifokor| `GET /api/doctor/icd10?q=`                       | XKT-10 kodlarini qidirish                  |
| Bemor   | `GET /api/appointments/records`                  | O'z tibbiy kartasi                         |
| Bemor   | `GET /api/appointments/{id}/record/pdf`          | O'z retseptini PDF holida olish            |
| Admin   | `GET/PUT /api/admin/doctors/{id}/schedule`       | Istalgan shifokorning ish jadvali          |
| Admin   | `GET/POST/DELETE /api/admin/doctors/{id}/time-off` | Shifokor ta'tillari                      |
| Admin   | `GET/POST/PUT/DELETE /api/admin/rooms`           | Xonalar                                    |
| Admin   | `DELETE /api/admin/reviews/{id}`                 | Nojo'ya izohni o'chirish                   |
| Admin   | `GET /api/admin/stats?from=&to=`                 | Statistika dashboard                       |
| Admin   | `GET /api/admin/users`, `PATCH .../{id}/block`, `.../unblock` | Bemorlarni bloklash            |
| Bemor   | `PATCH /api/appointments/{id}/reschedule`        | Qabulni boshqa vaqtga ko'chirish           |
| Bemor   | `POST /api/appointments/{id}/review`             | O'tkazilgan qabulga baho                   |
| Hamma   | `GET /api/doctors/{id}/reviews`                  | Shifokor haqidagi izohlar                  |
| Shifokor| `PATCH /api/doctor/appointments/{id}/note`       | Izoh yoki tashxis                          |
| Shifokor| `GET /api/doctor/patients/{id}/history`          | Bemorning qabullar tarixi                  |
| Shifokor| `GET/POST/DELETE /api/doctor/time-off`           | Ta'til va dam olish kunlari                |

## Muhim texnik qarorlar

**Ikki marta band qilishning oldini olish.** Service darajasidagi tekshiruv bir vaqtda kelgan ikki so'rovni
to'xtata olmaydi: ikkalasi ham "bo'sh" deb ko'rib, ikkalasi ham yozib qo'yadi. Shuning uchun asosiy himoya
PostgreSQL'ning `EXCLUDE USING gist` cheklovida: bitta shifokorda bekor qilinmagan ikki qabulning vaqt
oraliqlari kesisha olmaydi. Baza ikkinchi yozuvni rad etadi, ilova esa uni `409 Conflict` ga aylantiradi.
`AppointmentBookingIntegrationTest` 8 ta parallel so'rov bilan buni tekshiradi: faqat bittasi muvaffaqiyatli.

**Bo'sh vaqtlar saqlanmaydi, hisoblanadi.** Ish jadvali (`working_hours`) bo'yicha barcha slotlar olinadi,
band qilinganlari va o'tib ketganlari olib tashlanadi.

**Vaqt zonasi.** Barcha vaqtlar klinika zonasida (`Asia/Tashkent`) hisoblanadi. "Hozir" vaqti `Clock` bean
orqali olinadi, shuning uchun server qaysi zonada turishidan qat'i nazar qoidalar to'g'ri ishlaydi.

**Email xabarnomalar.** Xat tranzaksiya muvaffaqiyatli tugagandan keyin (`@TransactionalEventListener(AFTER_COMMIT)`)
va alohida oqimda (`@Async`) yuboriladi: band qilish bekor bo'lsa xat ketmaydi, pochta sekin bo'lsa foydalanuvchi kutmaydi.
Eslatmalarni `ReminderJob` har 10 daqiqada yuboradi, `reminder_sent_at` ustuni takroriy xatning oldini oladi.

**Statistika bazada hisoblanadi.** `GROUP BY`, `COUNT`, `SUM(CASE ...)` so'rovlari: qabullar Java'ga yuklanib sanalmaydi.

**Xizmatlar va davomiylik.** Qabullar shifokorning jadval qadami bo'yicha boshlanadi, qancha davom etishi esa
tanlangan xizmatga bog'liq. Narx va xizmat nomi qabulga nusxalanadi: keyin narx o'zgarsa, eski qabullar o'zgarmaydi.

**Jonli navbat (SSE).** Registrator bemorni "keldi" deb belgilaydi, shifokor chaqiradi, kutish zalidagi ekran
Server-Sent Events orqali darhol yangilanadi. Ekranga xabar faqat tranzaksiya tugagach (`AFTER_COMMIT`) yuboriladi.
Navbat raqami bitta atomik so'rov bilan olinadi (`INSERT ... ON CONFLICT DO UPDATE ... RETURNING`), shuning uchun
ikki registrator bir vaqtda ishlasa ham raqamlar takrorlanmaydi. Ekran ochiq, lekin unda bemor ismi yo'q.

**Bitta yozilish yo'li.** Bemor o'zi yozilsa ham, registrator yozsa ham bitta metod ishlaydi, shuning uchun
barcha qoidalar ikkala holatda bir xil.

**Tibbiy karta va maxfiylik.** Har bir tashrifga bitta yozuv: shikoyat, tashxis (XKT-10 kodi bilan), tavsiya va
retsept qatorlari. Bemor faqat o'z yozuvlarini ko'radi, shifokor faqat o'zi qabul qilgan bemorlarnikini.
Admin va registrator uchun tibbiy yozuvlarga manzil ataylab yo'q.

**Retsept PDF.** OpenPDF bilan serverda yaratiladi, shrift hujjat ichiga joylashtiriladi (lotin va kirill harflari).
Fayl JWT bilan himoyalangan va `Cache-Control: no-store` bilan qaytadi.

**Qabul holatlari:** `PENDING → CONFIRMED → COMPLETED / NO_SHOW`, istalgan faol holatdan `CANCELLED`.

**Shifokorni o'chirish** aslida faolsizlantirish: tarix saqlanadi, akkaunt bloklanadi, kelgusi qabullar
bekor qilinadi.

**Yagona xato formati:**

```json
{
  "timestamp": "2026-11-09T10:15:30Z",
  "status": 409,
  "error": "Conflict",
  "message": "Bu vaqt allaqachon band",
  "path": "/api/appointments"
}
```

## 3-bosqichda qo'shilganlar

| Imkoniyat | Qisqacha | Asosiy sinflar |
|---|---|---|
| Audit jurnali | Muhim amallar "kim, qachon, nima" ko'rinishida saqlanadi, asosiy amal bilan bitta tranzaksiyada | `audit/*` |
| Tibbiy karta tahriri | 24 soat erkin, keyin faqat sababi bilan; eski holat JSON nusxa sifatida saqlanadi | `RecordService`, `RecordRevision` |
| Oila a'zolari | Bitta akkauntdan farzand yoki ota-onani yozish; qabul va tibbiy tarix kishi bo'yicha ajratiladi | `family/*` |
| Kutish ro'yxati | Band kunga kutishga yozilish; vaqt bo'shasa hamma kutayotganlarga xabar | `waitlist/*` |
| Tahlil natijalari | PDF/JPG/PNG yuklash, tur fayl boshidagi baytlar bo'yicha tekshiriladi; fayl MinIO'da | `lab/*`, `storage/*` |
| Telegram bot | Akkauntni bir martalik kod bilan ulash, xabarnomalar, `/qabullar` buyrug'i; long polling | `telegram/*` |
| Redis | Ochiq shifokorlar ro'yxati keshi (versiya orqali tozalanadi) va login urinishlari hisobi | `cache/*`, `RedisLoginAttempts` |
| Ikki til | Xabarnomalar foydalanuvchi tilida (uz/ru) | `NotificationTexts` |

### Telegram botni yoqish

1. Telegram'da `@BotFather` ga `/newbot` yuboring, bot nomini bering va tokenni oling.
2. Shu papkada `.env.example` dan nusxa olib, `.env` nomli fayl yarating va tokenni yozing:
   `TELEGRAM_BOT_TOKEN=123456:ABC...`
3. `docker compose up --build` ni qayta ishga tushiring. Logda `Telegram bot ishga tushdi: @...` chiqadi.
4. Saytda Profil → "Telegramni ulash" ni bosing.

Token berilmasa, bot o'chiq turadi va ilova odatdagidek ishlaydi.

### Yangi manzillar

| Manzil | Kim | Nima |
|---|---|---|
| `GET/POST/PUT/DELETE /api/me/family` | bemor | oila a'zolari |
| `GET /api/me/telegram`, `POST /api/me/telegram/link`, `DELETE /api/me/telegram` | hamma | Telegram'ni ulash |
| `PUT /api/me/lang` | hamma | xabarnomalar tili |
| `GET/POST /api/appointments/waitlist`, `DELETE .../{id}` | bemor | kutish ro'yxati |
| `GET /api/appointments/lab-results`, `GET .../{id}/file` | bemor | tahlil natijalari |
| `POST /api/doctor/appointments/{id}/lab-results` | shifokor | tahlil yuklash |
| `GET /api/doctor/patients/{id}/lab-results`, `GET/DELETE /api/doctor/lab-results/{id}` | shifokor | ko'rish, o'chirish |
| `POST /api/reception/appointments/{id}/lab-results` | registrator | faqat yuklash |
| `GET /api/doctor/appointments/{id}/record/revisions` | shifokor | tuzatishlar tarixi |
| `GET /api/admin/audit` | admin | audit jurnali |

Qo'shimcha xizmat (docker-compose): Redis `localhost:6379`. Fayllar (tahlil natijalari) docker hajmida (`klinika-files`)
saqlanadi; MinIO'ga o'tish uchun `STORAGE_TYPE=minio` va `MINIO_*` o'zgaruvchilari yetarli (kod tayyor).

## 4-bosqichda qo'shilganlar (migratsiya V8)

| Funksiya | Qisqacha |
|---|---|
| **Kassa** | Qabul uchun hisob-faktura (narx qabul paytidagidan olinadi), chegirma, qisman to'lov, naqd/karta/o'tkazma. To'lov yozuvlari o'zgarmaydi va o'chirilmaydi. To'lov olingan hisobni bekor qilib bo'lmaydi. Har bir pul amali audit jurnalida. Qator qulfi (`PESSIMISTIC_WRITE`) bilan bir vaqtda ikki to'lov summani oshirib yubormaydi, bazada ham `CHECK (paid <= amount - discount)`. |
| **Kunlik kassa** | Sana bo'yicha jami, to'lov turi va kassir kesimida, qarzdorlar ro'yxati. |
| **Laborant** (yangi rol) | Shifokor buyurgan tahlillar navbati, natija faylini yuklaydi (PDF/JPG/PNG, magic-bytes tekshiruvi), buyurtma yopilganda bemorga email/Telegram xabar ketadi. Yuklangan faylni keyin ochib ko'ra olmaydi. |
| **Yo'llanma** | Shifokor boshqa mutaxassislikka yo'llanma yozadi, bemor "Tibbiy karta"da ko'radi. |
| **Qayta qabul** | Shifokor sana belgilaydi. Har kuni 09:00 da sanasiga 2 kun qolgan (yoki o'tgan, 14 kungacha) bemorlarga eslatma ketadi; bemor shu shifokorga allaqachon yozilgan bo'lsa, yuborilmaydi. |
| **Ish haqi** | Shifokorga foiz belgilanadi (`doctors.commission_percent`). Ish haqi = davrda qabul qilingan to'lovlar x foiz. Admin: jadval + CSV; shifokor: o'z daromadi. |
| **Hisobotlar** | Admin: tushum, kunlik grafik, qarz, kelmaganlar foizi, yangi/qaytgan bemorlar, shifokorlar va xizmatlar kesimi. Hisob-kitob SQL'da, CSV (Excel'da ochiladi, `;` ajratgich, UTF-8 BOM, formula inyeksiyasidan himoya). |

| Manzil | Kim | Nima |
|---|---|---|
| `GET /api/reception/invoices?date=`, `/invoices/debts`, `/invoices/{id}` | registrator, admin | hisoblar |
| `POST /api/reception/invoices`, `POST .../{id}/payments`, `PATCH .../{id}/cancel` | registrator, admin | hisob ochish, to'lov, bekor qilish |
| `GET /api/reception/cash?date=` | registrator, admin | kunlik kassa |
| `GET /api/appointments/invoices`, `/orders`, `/follow-ups` | bemor | hisoblar, buyurtmalar, qayta qabullar |
| `POST/GET /api/doctor/appointments/{id}/orders`, `PATCH /api/doctor/orders/{id}/cancel` | shifokor | tahlil / yo'llanma |
| `PUT/DELETE /api/doctor/appointments/{id}/follow-up`, `GET /api/doctor/follow-ups` | shifokor | qayta qabul |
| `GET /api/doctor/earnings?from=&to=` | shifokor | o'z daromadi |
| `GET /api/lab/orders`, `/orders/done`, `PATCH /api/lab/orders/{id}/start`, `POST .../{id}/result` | laborant | tahlillar navbati, natija |
| `POST /api/admin/users/laborants` | admin | laborant qo'shish |
| `GET /api/admin/reports`, `/reports/export?type=daily\|doctors\|services\|payments` | admin | hisobotlar |
| `GET /api/admin/payroll`, `/payroll/export`, `PUT /api/admin/payroll/doctors/{id}/commission` | admin | ish haqi |

## 5-bosqichda qo'shilganlar (migratsiyalar V9, V10)

- **Dori va ombor** (`/api/stock/*`): mahsulotlar, partiyalar (seriya, yaroqlilik muddati), kirim, chiqim (FEFO: avval muddati yaqin partiya), hisobdan chiqarish, tuzatish, ogohlantirishlar (kam qoldiq, muddati yaqin). Harakatlar o'chirilmaydi.
- **Shifokor shablonlari** (`/api/doctor/templates`): xulosa + retsept shabloni, tibbiy karta oynasida bir bosishda qo'llanadi.
- **Chek PDF** (`GET /api/reception/invoices/{id}/receipt`, bemor uchun `/api/appointments/invoices/{id}/receipt`): A5, kirill/lotin shrift ichiga joylangan.
- **Kassa smenasi** (`/api/reception/shifts/*`): to'lov qabul qilish uchun ochiq smena shart; yopishda kutilgan naqd va sanalgan naqd farqi. **Qaytarish** (refund) manfiy to'lov sifatida yoziladi, hisobot va ish haqiga avtomatik ta'sir qiladi.
- **Dori ichish eslatmasi**: retsept bandida `timesPerDay` + `days` bo'lsa, jadval avtomatik tuziladi; har 10 daqiqada Telegram eslatma (Telegram ulanmagan bo'lsa yuborilmaydi). `/api/appointments/medications`.
- **Bemor–shifokor yozishmasi** (`/api/appointments/{id}/chat`, `/api/doctor/appointments/{id}/chat`): qabuldan keyin 7 kun, o'qilmaganlar soni.
- **Natijalar jadvali** (`/api/lab/orders/{id}/values`, `/api/appointments/lab-values`): laborant ko'rsatkich + normani kiritadi, Past/Normada/Yuqori belgisi serverda hisoblanadi; shifokor dinamikani ko'radi.
- **Baholash (NPS)** (`/api/appointments/surveys`, `/api/admin/nps`, `/api/doctor/nps`): 0–10, har tugagan qabul uchun bir marta, 30 kun ichida; NPS = tavsiya qiluvchilar % − tanqidchilar %.
- **Xizmat bo'yicha ish haqi foizi** (`/api/admin/payroll/services`): xizmatdagi foiz shifokorning umumiy foizidan ustun.
- **Kutish vaqti** (`GET /api/queue/waits`): oldindagi bemorlar slotlari yig'indisi, 5 daqiqagacha yaxlitlanadi (taxminiy).

Ma'lum cheklovlar: NPS so'rovi faqat "O'tgan" ro'yxatida chiqadi (email/Telegram orqali yuborilmaydi); dori eslatmasi faqat Telegram; ombordan chiqim retseptga avtomatik bog'lanmagan (qo'lda); kutish vaqti taxmin.

## 5.1 yangilanish: yozishma tuzatildi, ombor avtomatlashtirildi (migratsiya V11)

- **Yozishma xatosi:** `ChatDialog` har renderda yangi `api` obyektini olib, serverga to'xtovsiz so'rov yuborardi. Endi so'rov faqat ochilganda va har 15 soniyada ketadi. Ctrl+Enter bilan yuborish qo'shildi.
- **Retsept ↔ ombor:** shifokor dori nomini omborga mos tanlasa (ro'yxatdan), retsept saqlanganda dori **avtomatik beriladi** (FEFO). Miqdor bo'sh bo'lsa: kuniga × kun, yoki 1. Qayta saqlash takror bermaydi (berilgani `stock_movements` bo'yicha hisoblanadi). O'chirish: `app.stock.auto-dispense: false`.
- **Berish navbati** (`GET /api/stock/pending`, `POST /api/stock/pending/{appointmentId}/dispense`): yetmagan yoki qo'lda berilishi kerak dorilar, "Hammasini berish" tugmasi.
- **Buyurtma ro'yxati** (`GET /api/stock/reorder`): kam qolgan mahsulotlar, tavsiya = max(2 × minimal, 30 kunlik sarf) − mavjud; ro'yxatni nusxalash, "Kirim" tugmasi.
- **Kunlik avtomatik ish** (06:15): muddati o'tgan partiyalar qoldig'i "Tizim" nomidan hisobdan chiqariladi.
- **Qulaylik:** qoldiq ro'yxatida qidiruv va filtrlar (Kam qolgan, Muddati yaqin, Faol emas), oxirgi yetkazib beruvchi eslab qolinadi, berish navbati har 30 soniyada yangilanadi.

## Testlar

```bash
mvn test        # Docker ishlab turishi kerak (Testcontainers haqiqiy PostgreSQL ko'taradi)
```

## Muhit o'zgaruvchilari

`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` (base64, kamida 32 bayt), `JWT_EXPIRATION_MINUTES`,
`CORS_ORIGINS`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `DEMO_DATA`.
Productionda `JWT_SECRET` va `ADMIN_PASSWORD` ni albatta o'zgartiring va `DEMO_DATA=false` qiling.
