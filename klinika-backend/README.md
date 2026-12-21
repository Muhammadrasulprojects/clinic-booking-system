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
| Admin  | admin@baxamed.uz            | Admin12345 (lokal; serverda `.env` dagi `ADMIN_PASSWORD`) |
| Demo Bemor | bemor@baxamed.uz | Patient12345 |
| Demo Shifokor | shifokor@baxamed.uz | Doctor12345 |
| Demo Registrator | registrator@baxamed.uz | Reception12345 |
| Demo Laborant | laborant@baxamed.uz | Laborant12345 |
| Shifokor (oddiy) | malika.yusupova@baxamed.uz, bobur.rahimov@baxamed.uz | Doctor12345 (faqat lokal: serverda bu parol avtomatik o'chiriladi) |

Saytda bular kirish sahifasidagi **"Demo sifatida kirish"** tugmalari bilan parolsiz ochiladi (admin demo yo'q).
Eski `@klinika.uz` manzillari V20 migratsiyasida avtomatik `@baxamed.uz` ga o'zgaradi.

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
`CORS_ORIGINS`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `DEMO_DATA`, `BACKUP_DIR` (standart `/backups`), `AUDIT_RETENTION_DAYS` (standart 730).
Productionda `JWT_SECRET` va `ADMIN_PASSWORD` ni albatta o'zgartiring va `DEMO_DATA=false` qiling.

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

## 8.1: bo'limlar olib tashlandi (migratsiya V15)

`departments` jadvali va mutaxassislikdagi bog'lanish o'chirildi; rahbar hisobotida "Bo'limlar" bloki va CSV'dagi ustun yo'q. Mutaxassisliklar, shifokorlar va yo'llanmalar o'zgarmadi.

## 9-bosqich: kirish xavfsizligi, ruxsatlar, audit, jonli yangilanish, bemor portali (migratsiya V16)

**Kirish (seanslar):**
- Access token qisqa (`JWT_EXPIRATION_MINUTES`, standart 15 daqiqa) va faqat brauzer xotirasida. Uzoq kirish HttpOnly cookie'dagi refresh token orqali (`klinika_rt`, `SameSite=Strict`, `Path=/api/auth`, productionda `Secure`). "Meni eslab qol": 30 kun, aks holda 12 soat va brauzer yopilganda o'chadi.
- Refresh token har ishlatilganda almashadi (rotation). Eski token qayta kelsa, seans yopiladi va jurnalga `TOKEN_REUSE_DETECTED` yoziladi (bir vaqtda ikki tab yangilasa — 30 soniya ichida 409 qaytadi va brauzer qayta urinadi).
- Bazada tokenning o'zi emas, SHA-256 xeshi (`user_sessions`).
- "Barcha qurilmalardan chiqish", parol almashishi va bloklash `users.tokens_valid_after` orqali eski access tokenlarni ham darhol bekor qiladi.
- Profilda faol seanslar ro'yxati (brauzer, IP, oxirgi faollik): bittasini yoki hammasini chiqarish.
- Endpointlar: `POST /api/auth/refresh`, `/logout`, `/2fa`, `/forgot-password`, `/reset-password`; `PUT /api/auth/password`; `GET /api/auth/sessions`, `DELETE /api/auth/sessions/{id}`, `POST /api/auth/sessions/logout-all`.

**Ikki bosqichli kirish (TOTP, RFC 6238):**
- Google/Microsoft Authenticator bilan ishlaydi.
- QR-kod SVG ko'rinishida (AWT kerak emas).
- Kalit bazada AES-GCM bilan shifrlangan (kalit `JWT_SECRET`dan hosil qilinadi).
- Bitta kod ikki marta ishlamaydi.
- 10 ta bir martalik zaxira kod (bazada xeshi).
- Admin xodimning 2FA'sini o'chira oladi (telefon yo'qolganda).
- Endpointlar: `/api/me/2fa` (`setup`, `enable`, `disable`, `recovery-codes`).

**Parol:**
- Talablar: 8–72 belgi, harf va raqam, keng tarqalgan parollar, email va ism-familiya rad etiladi (`PasswordPolicy`). Mavjud parollarga tegmaydi.
- "Parolni unutdim": emailga 30 daqiqalik bir martalik havola.
  - Javob akkaunt bor-yo'qligini oshkor qilmaydi.
  - Soatiga 3 tadan ko'p xat yuborilmaydi.
  - Lokal muhitda xatlar Mailpit'da: http://localhost:8025.
- Parol almashganda, 2FA yoqilganda yoki o'chirilganda egasiga ogohlantiruvchi xat yuboriladi.

**Xodim ruxsatlari (`Permission`):**
- Ruxsatlar: `APPOINTMENTS`, `CASH`, `REFUNDS`, `PACKAGES`, `CRM`, `STOCK`, `REPORTS`.
- Standart holat avvalgi xatti-harakatni saqlaydi. `REPORTS` standartda faqat adminda: uni registrator, shifokor yoki laborantga berish mumkin (ish haqi bundan mustasno).
- Admin "Akkauntlar" sahifasida har bir xodim uchun yoqadi yoki o'chiradi (`users.permissions`, `NULL` = standart).
- Ruxsatlar har so'rovda bazadan o'qiladi: o'zgarish darhol kuchga kiradi. Tekshiruv `SecurityConfig`da `PERM_*` authority bilan.

**Audit jurnali:**
- Filtrlar: guruh (xavfsizlik, tibbiy, pul...), amal, kim (ism yoki email), rol, sana oralig'i.
- Har yozuvda IP manzil.
- CSV eksport (10 000 tagacha).
- Xavfsizlik hodisalari: kirish (muvaffaqiyatli va muvaffaqiyatsiz), seanslar, parol, 2FA, ruxsatlar.
- Muvaffaqiyatsiz kirish alohida tranzaksiyada yoziladi (`REQUIRES_NEW`), shuning uchun xato bilan tugasa ham jurnalda qoladi.

**Jonli yangilanish (`GET /api/live/stream`, Server-Sent Events):**
- Qabul, hisob/to'lov, tahlil, ombor, so'rovlar o'zgarsa, tegishli ekranlar o'zi yangilanadi. Bu `@EntityListeners(LiveEntityListener)` orqali bitta joyda.
- Suhbatda yangi xabar faqat ikki ishtirokchiga boradi.
- Xabarlar tranzaksiya muvaffaqiyatli tugagandan keyin yuboriladi va birlashtiriladi.
- Xabarda ma'lumot yo'q, faqat "nima o'zgardi": brauzer ro'yxatni odatdagi API orqali, o'z huquqlari bilan oladi.
- Ulanishlar xotirada (bitta backend nusxasi uchun). nginx'da `/api/(live|queue)/stream` bufersiz uzatiladi.

**Bemor portali:**
- "Tibbiy ko'chirma" PDF: sog'liq profili, tashriflar (tashxis, retsept, tavsiya), tahlil ko'rsatkichlari, dorilar, ma'lumotnomalar va yuklangan PDF/rasm tahlillar (25 MB gacha).
  - Endpoint: `GET /api/appointments/medical-summary.pdf?familyMemberId=&from=&to=&attachments=`.
- Kalendar:
  - Bitta qabul `.ics` fayli: `/api/appointments/{id}/calendar.ics`.
  - Obuna havolasi: `/api/calendar/{maxfiy-kalit}.ics`. Google/Apple/Outlook o'zi yangilaydi, 2 soat oldin eslatma beradi. Shifokor uchun ham ishlaydi (bemor ismi qisqartirilgan, tashxis yo'q).
  - Havola yangilanishi yoki o'chirilishi mumkin.

**Kod tozalash:**
- Kod ichidagi to'liq paket nomlari importga o'tkazildi.
- PDF shriftlari va bloklari bitta `PdfKit`da.
- QR-kod `QrCodes`da.
- `Csv` `common` paketiga ko'chdi.
- Eskirgan `NotificationTexts.ru()` olib tashlandi.

**Testlar:**
- `Stage9IntegrationTest`: refresh rotation, eski tokenni qayta ishlatish, 2FA bilan kirish, zaxira kod, parol almashishi, ruxsatlar va audit, kalendar obunasi, tibbiy ko'chirma PDF.
- Unit testlar: `TotpTest` (RFC 6238 test vektorlari), `PasswordPolicyTest`, `PermissionTest`, `IcsTest`.

`/api/version` endi `{"version":"9.0","schema":16}`.

## 10-bosqich: baholar tuzatildi, xizmatlar katalogi, dori narxlari, shifokor tarixi (migratsiya V17)

- **Bemor baholari (NPS) tuzatildi**: izohlar SQL so'rovida matn bo'laklari bo'sh joysiz yopishgan edi (`< ?ORDER BY` → PostgreSQL "trailing junk after parameter"), shuning uchun admin va shifokor sahifasi doim xato berardi. Baho so'rovi endi bemorning "Qabullarim" sahifasida ikkala tabda ham ko'rinadi.
- **Xizmatlar katalogi** (`service_catalog`, `/api/admin/service-catalog`):
  - xizmat bir marta yaratiladi va unga shifokorlar ulanadi (`PUT /{id}/doctors`) yoki ajratiladi;
  - shifokor sahifasidan ham qo'shish mumkin (yangi xizmat yoki `POST /{id}/doctors/{doctorId}` — "Katalogdan");
  - har bir shifokorda alohida yozuv (`services`) qoladi: o'z narxi, ish haqi foizi, eski qabullar va paketlar o'zgarmaydi;
  - bog'lash bazadagi trigger orqali: xizmat qayerdan qo'shilmasin, nomi bo'yicha (katta-kichik harf farqsiz) katalogga bog'lanadi, yo'q bo'lsa yaratiladi;
  - katalogda nom/davomiylik o'zgarsa hamma shifokorda yangilanadi, narx esa tanlansa;
  - shifokorni chiqarish yozuvni o'chirmaydi, yashiradi.
- **Ombor narxlari**:
  - `stock_items.price` — sotish narxi (1 birlik);
  - `stock_batches.unit_cost` — kirim narxi;
  - mahsulot javobida `stockCost` (qoldiqning kirim narxidagi qiymati), berish navbatida `amount`.
- **Shifokorning barcha qabullari**: `GET /api/doctor/appointments/history?status=&q=&from=&to=&page=`. O'tgan, tugagan, bekor qilingan va kelmagan qabullar, yangilari birinchi; holat, bemor (yoki oila a'zosi) ismi va sana bo'yicha filtr.
- Testlar: `Stage10IntegrationTest`.

`/api/version` endi `{"version":"10.0","schema":17}`.

**Muhim:** Docker yig'ishda testlar o'tkazib yuboriladi. Ularni ishga tushirish uchun (Docker Desktop yoqilgan holda) `mvn test` buyrug'ini bering. NPS xatosini mavjud test ushlashi kerak edi, lekin testlar ishga tushirilmagani uchun sezilmagan.

## 11-bosqich: zaxira nusxalar, audit arxivi, tezroq ochiq sahifalar (migratsiya V18)

### Kundalik zaxira nusxa (`backup` konteyneri)
`docker compose up -d` endi `klinika-backup` konteynerini ham ishga tushiradi (postgres:16-alpine + cron, qo'shimcha o'rnatish shart emas):

- **Har kuni 02:30 da** (Toshkent vaqti) `pg_dump -Fc` bilan baza nusxasi va yuklangan fayllar (`klinika-files`) nusxasi olinadi.
- **Saqlanadi:** oxirgi 7 kunlik + 4 haftalik (yakshanba) nusxa (`KEEP_DAILY`, `KEEP_WEEKLY`). Eskilari o'zi o'chiriladi.
- **Har bir nusxa tekshiriladi:** vaqtinchalik `klinika_restore_check` bazasiga tiklanadi, jadvallar va qabullar soni solishtiriladi. Natija `backups/status.json` da.
- Nusxalar loyiha papkasidagi **`backups\`** ichida: `daily\`, `weekly\`, `files\`, `backup.log`.
- Birinchi ishga tushirishda darhol bitta nusxa olinadi.
- **Admin → Yana → Tizim** sahifasida oxirgi natija, fayllar ro'yxati va "Hozir nusxa olish" tugmasi bor (so'rov bir daqiqa ichida bajariladi).

> **Muhim:** nusxa shu kompyuterning o'zida turadi. Disk buzilsa, nusxa ham yo'qoladi. Haftada bir marta `backups\weekly` papkasini boshqa diskka, fleshkaga yoki bulutga ko'chirib qo'ying.

Qo'lda nusxa olish (PowerShell):
```powershell
docker compose exec backup /opt/backup/run-backup.sh
Get-Content .\backups\status.json
```

### Nusxadan tiklash
```powershell
docker compose stop api
docker compose exec backup sh /backup/restore.sh klinika_2026-11-25_023000.dump
docker compose start api
```
Skript 10 soniya kutadi (bekor qilish: Ctrl+C), hozirgi bazani `daily\before-restore_*.dump` nomi bilan saqlaydi, keyin tiklaydi. Fayl nomini `backups\daily` yoki `backups\weekly` ichidan oling.

Yuklangan fayllarni tiklash (kerak bo'lsa): `backups\files\` ichidagi papkani `klinika-files` volume'iga qaytarish:
```powershell
docker run --rm -v klinika-backend_klinika-files:/files -v ${PWD}\backups\files:/src alpine sh -c "cp -a /src/. /files/"
```

Linux serverda: `backups/` papkasiga `api` konteyneri foydalanuvchisi ham yoza olishi kerak ("Hozir nusxa olish" tugmasi so'rov faylini shu yerga yozadi): `chmod 777 backups` yoki egasini moslang.

### Audit jurnali arxivi
- Har kecha 03:45 da **2 yildan eski** jurnal yozuvlari `audit_log_archive` jadvaliga ko'chiriladi (5000 tadan, har bir to'plam alohida tranzaksiyada). Ular o'chmaydi va zaxira nusxaga kiradi, faqat "Jurnal" sahifasida ko'rinmaydi. Muddat: `AUDIT_RETENTION_DAYS` (standart 730, kamida 30).
- Shu bilan birga 7 kundan ortiq muddati o'tgan parol tiklash tokenlari o'chiriladi.
- Admin → Tizim sahifasida jurnal va arxivdagi yozuvlar soni, "Arxivlash" tugmasi.

### Tezlik
- **Ochiq sahifalar keshi (Redis, 5 daqiqa):** shifokorlar ro'yxati (avvaldan bor edi), endi **shifokor profili** va **mutaxassisliklar** ham. Shifokor, mutaxassislik, ish jadvali, ta'til, sharh yoki xona o'zgarsa, kesh darhol tozalanadi (tranzaksiya tugagandan keyin).
- Frontend avval ochilgan sahifani darhol ko'rsatib, orqada yangilaydi (frontend README'siga qarang).

### Yangi manzillar (faqat ADMIN)
| Metod | Manzil | Vazifasi |
|---|---|---|
| GET | `/api/admin/system` | `{backups, audit}` holati |
| POST | `/api/admin/system/backups/run` | Hozir nusxa olishni so'rash (202) |
| POST | `/api/admin/system/audit/archive` | Eski yozuvlarni hozir arxivlash |

`/api/version` endi `{"version":"11.0","schema":18}`.

## 12-bosqich: katta servislar bo'lindi (ishlash va API o'zgarmadi)

Har bir sinf bitta vazifa bajaradi; SQL so'rovlari va xabar matnlari aynan o'zi ko'chirildi (avtomatik solishtirildi):

| Avval | Endi |
|---|---|
| `report/ManagementReportService` (497 qator) | `ManagementReportService` (yig'ish va kesh, 98) + `ReportMetrics` (SQL so'rovlari) + `ReportInsights` (oddiy tildagi xulosalar, bazaga murojaatsiz) |
| `stock/StockService` (426) | `StockService` (katalog, kirim, berish, hisobdan chiqarish) + `StockLedger` (qoldiqni o'zgartiradigan yagona joy) + `PrescriptionDispenseService` (retsept bo'yicha avtomatik berish, berish navbati) + `StockMapper` |
| `appointment/AppointmentService` (423) | `AppointmentService` (yozilish, ko'chirish, bekor qilish, holatlar) + `AppointmentQueryService` (faqat o'qish: bemor, shifokor, registratura, admin ro'yxatlari) |
| `portal/MedicalSummaryService` (363) | `MedicalSummaryService` (ma'lumot yig'ish, ruxsat, ilovalar) + `MedicalSummaryPdf` (PDF chizish) + `MedicalSummaryData` + `PdfMerge` |

Yordamchi sinflar (`ReportMetrics`, `StockLedger`, `MedicalSummaryPdf` va h.k.) package-private: paketdan tashqarida faqat ochiq servislar ko'rinadi.

## 13-bosqich: tushunarli xato xabarlari

Yopilgan qabul bilan amal qilinganda xabarda kod ("holati: CANCELLED") o'rniga oddiy jumla chiqadi: "Bu qabul bekor qilingan", "Bu qabul allaqachon yakunlangan", "Bu qabulga bemor kelmagan deb belgilangan" (`AppointmentStatus.whyClosed()`, uz/ru/en). API o'zgarmadi, versiya 11.0 / schema 18.

## 14-bosqich: dori qabul tartibi

- Retseptdagi "kuniga necha mahal" va "necha kun" endi bir-biridan mustaqil saqlanadi ("kuniga 2 mahal" kun sonisiz ham yo'qolmaydi). Ichish eslatmasi avvalgidek faqat ikkalasi ham to'ldirilganda yoqiladi.
- PDF'larda (retsept, tibbiy ko'chirma) "Qabul qilish tartibi" va "Muddat" shifokor matn yozmagan bo'lsa, shu qiymatlardan tanlangan tilda yoziladi: "Kuniga 2 mahal / 2 раз(а) в день / 2 times a day", "5 kun / 5 дн. / 5 days" (`RecordResponse.Item.howOften/howLong`).
- API o'zgarmadi: versiya 11.0 / schema 18.

## 15-bosqich: xizmat paketlari olib tashlandi (migratsiya V19)

- `servicepackage` moduli, `/api/admin/packages`, `/api/reception/packages*`, `/api/reception/patient-packages/*`, `/api/appointments/my-packages` manzillari va `PACKAGES` ruxsati olib tashlandi.
- V19: paket jadvallari (`service_packages`, `service_package_items`, `patient_packages`, `patient_package_items`, `package_payments`, `package_usages`) o'chiriladi. Xodimlarning saqlangan ruxsatlaridan `PACKAGES` olinadi (faqat shu ruxsati bo'lgan xodim ruxsatsiz qoladi, rol bo'yicha standartga qaytmaydi).
- Tarix saqlanadi: eski hisoblardagi `PACKAGE` usulidagi to'lovlar va chekdagi "Paket" yozuvi, audit jurnalidagi `PACKAGE_*` yozuvlari, yopilgan smenalarning kutilgan summasi o'zgarmaydi. Yangi to'lovda `PACKAGE` usulini tanlab bo'lmaydi.
- Rahbar hisobotidan paket sotuvi va paketdan ishlatilgan xizmatlar olib tashlandi. Kassa tushumi endi faqat naqd/karta/o'tkazma to'lovlari (o'chirilgan paket sotuvlari tarixiy hisobotlarda ko'rinmaydi).
- Versiya: `{"version":"15.0","schema":19}`.

> V19'dan oldin zaxira nusxa olingan bo'lsa (Admin → Tizim), paket ma'lumotlari o'sha nusxada qoladi.

## 16-bosqich: baholash, mijozlar, laboratoriya, tizim holati va tarjima

- **Baholash.** Har bir tugagan qabuldan keyin bemordan shifokorga 1–5 yulduz baho so'raladi (oxirgi 30 kun, baho qo'yilmagan qabullar). "Klinikamizni do'stlaringizga tavsiya qilarmidingiz?" (0–10) savoli bemorga **faqat bir marta** — birinchi baholash kartochkasida beriladi: `GET /api/appointments/surveys` javobida `askClinic`. Ikkinchi marta klinika bahosi yuborilsa — 409.
- **Mijozlar (CRM).** Ro'yxat qoidasi: bemor sabab paydo bo'lganda ro'yxatga tushadi va shu ro'yxat bo'yicha natija yozilgach chiqadi. "Javob bermadi" — ro'yxatda qoladi; "Qachon qayta bog'lanish" sanasi berilsa — o'sha kuni yana chiqadi; yangi sabab (yangi qarz, yangi kelmay qolish) — yana ro'yxatda. `GET /api/reception/crm/segments/{key}?withDone=true` — bog'lanilganlar ham (`done=true`). Qayta ko'rik ro'yxatida bemor bir marta chiqadi (eng so'nggi tavsiya, oxirgi 90 kun). Sabab matni (`detail`) so'rov tilida.
- **Laboratoriya.** Yopilgan buyurtma natijalarini laborant 24 soat ichida tuzata oladi (`POST /api/lab/orders/{id}/values`): holat o'zgarmaydi, bemorga qayta xabar ketmaydi, jurnalga yoziladi.
- **Tizim.** `backup` konteyneri har daqiqada `/backups/heartbeat` yozadi. `GET /api/admin/system` javobida `backups.alive`, `heartbeatAt`, `requestedAt`: xizmat to'xtab qolsa admin sahifasida ogohlantirish chiqadi.
- **Tarjima.** Audit jurnali tafsilotlari, CSV sarlavhalari va Telegram javoblari ham tanlangan tilda.
- Migratsiya yo'q. Versiya: `{"version":"16.0","schema":19}`.

## Internetga chiqarish (baxamed.uz)

Alohida fayl: `docker-compose.prod.yml` (alohida loyiha nomi `baxamed` va o'z hajmlari, parollar `.env` dan). Ikki usul:

- **Bepul, o'z kompyuteringizdan** (Cloudflare Tunnel): [`deploy/HOME-TUNNEL.md`](deploy/HOME-TUNNEL.md)
  ```powershell
  powershell -ExecutionPolicy Bypass -File deploy\gen-env.ps1 baxamed.uz   # .env, keyin TUNNEL_TOKEN qo'shiladi
  docker compose -f docker-compose.prod.yml --profile tunnel up -d --build
  ```
- **O'z serveri (VPS)**, HTTPS Caddy orqali: [`deploy/DEPLOY.md`](deploy/DEPLOY.md)
  ```bash
  sh deploy/setup-server.sh && sh deploy/gen-env.sh baxamed.uz siz@email.uz
  docker compose -f docker-compose.prod.yml --profile vps up -d --build
  ```

Frontend nginx endi oldidagi proksidan (Caddy) kelgan haqiqiy foydalanuvchi IP manzili va `https` belgisini backendga uzatadi
(faqat ichki tarmoq manzillariga ishoniladi).

## 16.1-versiya: demo kirish va vaqtinchalik parol (migratsiya V20)

- **Kirish sahifasi:** "Sinov uchun akkauntlar" bloki olib tashlandi. O'rniga **"Demo sifatida kirish"** tugmalari bor: Bemor, Shifokor, Registrator, Laborant
  (`GET /api/auth/demo`, `POST /api/auth/demo {"role":"DOCTOR"}`). Ular faqat `DEMO_DATA=true` bo'lsa ishlaydi.
  Admin demo yo'q: u boshqa foydalanuvchilarni bloklashi va sozlamalarni o'zgartirishi mumkin edi.
- **Demo akkauntlar** (`users.demo`): unga hamma kiradi, shuning uchun parol, ism, 2FA, Telegram va "hamma qurilmalardan chiqish" taqiqlangan (403).
  Saytda "Demo rejim" ogohlantirishi turadi.
- **Parolni unutgan foydalanuvchi:** parollar BCrypt xeshi sifatida saqlanadi, ularni hech kim, admin ham ko'ra olmaydi va bu ataylab shunday.
  Admin → Foydalanuvchilar → **"Vaqtinchalik parol"** (`POST /api/admin/users/{id}/temp-password`): yangi parol faqat shu javobda bir marta
  ko'rinadi, eski parol va seanslar darhol ishlamay qoladi, foydalanuvchi birinchi kirishda o'z parolini qo'yadi (`must_change_password`).
  Admin o'zi va boshqa adminlar uchun bu amalni bajara olmaydi. Amal jurnalga yoziladi (`TEMP_PASSWORD_ISSUED`).
- `klinika.uz` → `baxamed.uz`: standart admin `admin@baxamed.uz`, demo akkauntlar yangi domenda.
- Versiya: `{"version":"16.1","schema":20}`.

## 16.2-versiya: to'rtta demo, to'liq jurnal, oson zaxira nusxa (migratsiya V21)

- **Demo akkauntlar faqat to'rtta:** Demo Bemor, Demo Shifokor, Demo Registrator, Demo Laborant. Qolgan hamma oddiy akkaunt.
  V21: avvalgi demo kardiolog `shifokor@baxamed.uz` / "Demo Shifokor" bo'ladi (jadvali va xizmatlari bilan); Malika Yusupova va Bobur Rahimov oddiy shifokor.
  `APP_ENV=production` da oddiy namunaviy shifokorlarning kodda yozilgan paroli (`Doctor12345`) ishga tushishda tasodifiy parolga almashtiriladi:
  kerak bo'lsa admin ularga "Vaqtinchalik parol" beradi. Eski yozuvlardagi nomlar (hisob, smena va h.k.) tarix sifatida o'zgarmaydi.
- **Jurnalda barcha amallar:** o'z yozuvi bo'lmagan har bir muvaffaqiyatli o'zgartirish so'rovi (POST/PUT/PATCH/DELETE) ham yoziladi
  (`ApiAuditInterceptor`, amallar `ACTION_*`, tafsilotda so'rov yo'li, masalan `POST /api/stock/items`). Sahifa yo'lni oddiy nomga aylantiradi
  ("Omborga mahsulot qo'shildi"). So'rov tanasi (tashxis, parol, xabar) yozilmaydi. Xato so'rovlar va token yangilash yozilmaydi.
  Kirmagan foydalanuvchi (ro'yxatdan o'tish va h.k.) "Mehmon" bo'lib ko'rinadi. Yangi guruh: "Boshqa".
- **Zaxira nusxa:** Admin → Tizim sahifasidan bazani (`GET /api/admin/system/backups/download?name=`) va yuklangan fayllarni ZIP'da
  (`GET /api/admin/system/files.zip`) yuklab olish mumkin. Har bir yuklab olish jurnalga yoziladi (`BACKUP_DOWNLOADED`). Nom faqat
  `daily/` va `weekly/` dagi nusxa bo'lishi mumkin. Tiklash buyruqlari sahifada shu kompyuterdagi to'plamga moslab ko'rsatiladi
  (`APP_ENV=production` bo'lsa `docker compose -f docker-compose.prod.yml`).
- Versiya: `{"version":"16.2","schema":21}`.

## 16.3-versiya: demo va haqiqiy klinika ajratildi, parolni tiklash (migratsiya V22)

**Ikki dunyo.** `users.demo` bayrog'i: demo akkauntlar va ular yaratgan bemorlar "demo dunyo"da, qolgani "haqiqiy" dunyoda. Yozuvning dunyosi bemori bo'yicha aniqlanadi.
- Demo bemor faqat Demo Shifokorga yoziladi; Demo Shifokor haqiqiy saytdagi shifokorlar ro'yxatida ko'rinmaydi.
- Demo registrator, kassa, CRM, laboratoriya va navbat faqat demo bemorlarni ko'radi. Boshqa dunyo yozuviga murojaat "Topilmadi" qaytaradi (`common/World.check`).
- Demo rejimda ombor faqat ko'rish uchun. Demo shifokor so'rovlari avtomatik tasdiqlanadi va admin ro'yxatiga tushmaydi.
- **Hisobotlar va jurnal:** V22 `world_real` va `world_demo` sxemalarida ko'rinishlar (view) yaratadi. Hisobot tranzaksiyasi `World.enterReports()` bilan `SET LOCAL search_path` qiladi, shuning uchun mavjud SQL so'rovlar o'zgarmay faqat bitta dunyoni ko'radi. Admin `?demo=true` bilan demo hisobot va jurnalni ko'radi (saytda "Haqiqiy klinika | Demo" almashtirgichi).
- **Kelgusi migratsiyalar uchun qoida:** V22 dagi jadvallarning ustunini o'chirish yoki turini o'zgartirishdan oldin ko'rinishlarni DROP qilib, keyin qayta yarating.

**Parolni unutganda:**
- Email yoki Telegram ulangan bo'lsa, havola o'sha yerga boradi (`GET /api/auth/recovery` qaysi biri yoqilganini aytadi).
- Bemorga registrator vaqtinchalik parol beradi: `POST /api/reception/patients/{id}/temp-password`.
- Xodimga admin vaqtinchalik parol beradi.
- Adminning o'zi parolini unutsa: `.env` da `RESET_ADMIN_PASSWORD=true` → qayta ishga tushirish → kirish → `false` (batafsil `deploy/HOME-TUNNEL.md`, 10-bo'lim).

Internetdagi saytda backend ishlamasa, mehmonlar texnik buyruqlarni emas, oddiy xabarni ko'radi.

Versiya: `{"version":"16.3","schema":22}`. Test: `Stage163IntegrationTest`.

## 16.4-versiya: bemor kartasi barcha xodimlarga, registrator oila a'zosini qo'shadi (migratsiya yo'q)

- **Bemor kartasi:** `GET /api/staff/patients?q=` (qidiruv) va `GET /api/staff/patients/{id}/card?memberId=`. Shifokor, registrator, laborant va admin ko'radi (`/api/staff/**`). Kartada: sog'liq profili, qabullar, xulosa va retseptlar, tahlil fayllari (`GET /api/staff/lab-results/{id}/file`), ko'rsatkichlar, oila a'zolari. Har bir ochilish jurnalga `RECORD_HISTORY_VIEWED` bo'lib yoziladi (kim, qaysi bemor). Demo xodim faqat demo bemorni ochadi (`World.patient`).
- Shifokor endi qabul qilmagan bemorining tarixini ham ko'radi (avval faqat qabul qilgan bemorini ko'rardi).
- **Oila a'zolari registraturada:** `GET/POST /api/reception/patients/{id}/family`, `PUT .../family/{memberId}` (APPOINTMENTS ruxsati). Qoidalar bemorning o'zi qo'shgandagi bilan bir xil.
- `POST /api/reception/appointments` endi `familyMemberId` qabul qiladi: registrator bola yoki ota-onani bemor akkaunti orqali yozadi. Boshqa bemorning oila a'zosi berilsa, "topilmadi".
- `OrderResponse` ga `patientId` va `familyMemberId` qo'shildi (laboratoriyada bemor ismidan kartaga o'tish uchun).

Versiya: `{"version":"16.4","schema":22}`. Test: `Stage164IntegrationTest`.

## 16.5-versiya: admin hamma ishni qila oladi (migratsiya yo'q)

- `/api/lab/**` endi ADMIN uchun ham ochiq: admin laborant o'rniga natija kirita oladi (`SecurityConfig`).
- Admin registratura, kassa, CRM va bemor kartasiga avvaldan kira olardi. Endi bularning hammasi frontenddagi admin bosh sahifasida (`/admin`) bitta joyda.

Versiya: `{"version":"16.5","schema":22}`.

## 16.6-versiya: haqiqiy email, kassir va omborchi, Telegram xabarlari, xatolar jurnali, CI (migratsiya V23)

- **Yangi rollar:** `CASHIER` (kassir) va `WAREHOUSE` (omborchi).
  - Ruxsatlari `Permission` orqali: kassirga standart CASH va REFUNDS, omborchiga STOCK. Ikkalasiga REPORTS ixtiyoriy.
  - Admin ularni `POST /api/admin/users/cashiers` va `/warehouse` bilan yaratadi.
  - Kassir `/api/reception/**` ni faqat o'qiy oladi: yozish, CRM va parol tiklash ruxsat bilan yopiq. Tibbiy kartani ko'rmaydi.
  - Ikkalasi uchun demo akkaunt bor.
- **Haqiqiy email:**
  - Saytda ro'yxatdan o'tganda emailga 6 xonali kod boradi (`EmailVerificationService`): 15 daqiqa amal qiladi, 5 ta urinish beriladi, qayta yuborish ≥60 soniyada bir va soatiga 5 tagacha. Bazada kodning xeshi saqlanadi.
  - Kod kiritilmaguncha kirishda `403 EMAIL_NOT_VERIFIED` qaytadi.
  - Endpointlar: `POST /api/auth/verify-email` va `/verify-email/resend`.
  - Tasdiqlanmagan emailni haqiqiy egasi qayta ro'yxatdan o'tib egallay oladi.
  - Email sozlanmagan bo'lsa, onlayn ro'yxatdan o'tish yopiq (`/api/auth/recovery` → `registration: false`).
  - Mavjud akkauntlar tasdiqlangan hisoblanadi. Testlarda `app.auth.verify-email=false`.
- **Parol tiklash:**
  - `GET /api/auth/reset-password/{token}` havola yaroqliligini oldindan aytadi.
  - Email orqali tiklash emailni ham tasdiqlaydi.
  - Barcha yo'llar `deploy/HOME-TUNNEL.md` 10-bo'limida.
- **Telegram xabarlari (`StaffAlerts`):**
  - Shifokorga: yangi qabul.
  - Adminga: yangi so'rov, yangi server xatosi, kunlik zaxira nusxa tekshiruvi (09:10).
  - Bot sozlash yo'riqnomasi HOME-TUNNEL 12-bo'limida.
- **Xatolar jurnali (`error_events`):**
  - Brauzer xatolari `POST /api/errors` orqali, server xatolari esa `GlobalExceptionHandler` orqali yoziladi.
  - Bir xil xato bitta yozuvga birlashadi.
  - Admin ularni `/api/admin/errors` orqali ko'radi.
  - 90 kundan eskilari o'chiriladi.
- **Testlar:** `Stage166IntegrationTest`. Unda email kodi, yangi rollar va **8 ta parallel yozilishdan faqat bittasi o'tishi** tekshiriladi.
- **CI:** `.github/workflows/ci.yml` (`mvn verify` Testcontainers bilan). Monorepo uchun `deploy/ci-monorepo.yml`.
- **O'rnatish:** `deploy/deploy.ps1` `.env` ni tekshiradi yoki tiklaydi, saytni yig'adi va API versiyasini ko'rsatadi.

Versiya: `{"version":"16.6","schema":23}`.

## 16.7-versiya: kuchaytirilgan Telegram bot (migratsiya yo'q)

- **Tugmali menyular:** `BotRouter`, `BotReply`, inline klaviatura (`callback_data` qisqa kodlar). Tugma bosilganda xabar almashtiriladi (`editMessageText`), shuning uchun chat to'lib ketmaydi. Telegram'ning "Menyu" tugmasidagi buyruqlar uz/ru/en tillarida (`setMyCommands`).
- **Rolga qarab:**
  - bemor: qabullar (bekor qilish bilan), botda qabulga yozilish (4 qadam, `AppointmentService.book` orqali), navbat va talon, natijalar;
  - shifokor: bugungi va ertangi jadval;
  - registrator, kassir, admin: bugungi ko'rsatkichlar;
  - laborant: tahlil navbati;
  - omborchi: ombor ogohlantirishlari.
- **Qoidalar:**
  - Har bir amal xizmat qatlami orqali, foydalanuvchi nomidan bajariladi (`SecurityContext`), shuning uchun audit va qoidalar saytdagidek ishlaydi.
  - Bot faqat haqiqiy (demo emas) shifokorlarni ko'rsatadi.
  - Chat bo'yicha cheklov: 10 soniyada 15 ta so'rov.
- **Qabul xabarlari** tugmali va HTML formatda.
- **Test:** `Stage167IntegrationTest`. Unda botda to'liq yozilish va bekor qilish, ulanmagan chat, begona qabulni bekor qilib bo'lmasligi, shifokor jadvali va admin ko'rsatkichlari tekshiriladi.

Versiya: `{"version":"16.7","schema":23}`.

## 16.8-versiya
Faqat versiya raqami o'zgardi (`{"version":"16.8","schema":23}`). Tuzatishlar frontendda, ular frontend README'sida yozilgan.

## 16.9-versiya: email admin panelidan, shifokor rasmi, ro'yxatdan o'tish tuzatildi (migratsiya V24)

- **Email (SMTP) saytning o'zida sozlanadi:** Admin → Tizim → Email. `GET/PUT/DELETE /api/admin/system/mail`, `POST /api/admin/system/mail/test`.
  - `MailSettingsService`: sozlama `.env` dan yoki `app_settings` jadvalidan (admin saqlagan bo'lsa, u ustun). Parol `SecretBox` bilan shifrlanadi va javobda hech qachon qaytmaydi.
  - Gmail, Yandex, Mail.ru uchun jo'natuvchi manzili avtomatik login manziliga tenglanadi (ular boshqa manzildan yuborishni rad etadi yoki almashtiradi). Gmail ilova parolidagi probellar olib tashlanadi. 465-port uchun SSL (`MAIL_SSL=true`).
  - "Sinov xati": avval serverga ulanadi (`testConnection`), keyin xat yuboradi. Xato oddiy tilda tushuntiriladi (`MailErrors`: login/parol, ulanish, shifrlash, jo'natuvchi, qabul qiluvchi).
- **Ro'yxatdan o'tish ishonchli bo'ldi:**
  - Tasdiqlash kodi endi fonda emas, darhol yuboriladi. Xat ketmasa, bemor 503 va aniq xabar oladi, akkaunt yaratilmaydi (tranzaksiya bekor). Avval kod "yuborildi" deyilardi, lekin xat yetib bormasdi.
  - Har bir yuborilmagan xat sababi admin sahifasida, xatolar jurnalida (`ErrorLogService.mail`, alohida tranzaksiyada) va Telegram'da.
  - Zaif parol va noto'g'ri taklif kodi maydon xatosi bo'lib qaytadi (`FieldException` → `fieldErrors`). Noto'g'ri taklif kodi avval jimgina e'tiborsiz qolardi.
- **Shifokor rasmi:** `POST/DELETE /api/admin/doctors/{id}/photo`, ochiq `GET /api/doctors/{id}/photo?v=<xesh>`.
  - Fayl omborida saqlanadi (zaxira nusxaga kiradi). Turi birinchi baytlaridan tekshiriladi (JPG, PNG, WebP), 5 MB gacha.
  - Manzildagi xesh tufayli rasm bir yil keshlanadi, almashganda esa darhol yangilanadi. Eski fayl tranzaksiya muvaffaqiyatli tugagandan keyin o'chiriladi.
- **Yashirin xato tuzatildi:** `world_real`/`world_demo` ko'rinishlari V23 da qo'shilgan `users.email_verified` ustunini ko'rmasdi. Shu sababli hisobot, maosh, statistika va jurnal so'rovlari foydalanuvchini o'qiganda "column email_verified does not exist" xatosi chiqishi mumkin edi.
  - V24 ko'rinishlarni `refresh_world_views()` funksiyasi bilan qayta yaratadi.
  - Kelgusida shu jadvallarga ustun qo'shgan migratsiya oxirida `SELECT refresh_world_views();` chaqiriladi.
  - Test barcha ko'rinishlar jadval ustunlari bilan bir xilligini tekshiradi.
- **Navbat ekrani:** jonli oqimlarga `Cache-Control: no-cache, no-transform` va `X-Accel-Buffering: no` qo'shildi, shunda Cloudflare oqimni siqib, ushlab qolmaydi.
- **Test:** `Stage169IntegrationTest`. Pochta serveri ataylab yopiq portga qaratilgan va quyidagilar tekshiriladi:
  - aniq xato chiqadi va akkaunt yaratilmaydi;
  - maydon xatolari;
  - admin sozlamasi `.env` dan ustun turadi, parol shifrlangan;
  - sinov xati sababni tushuntiradi;
  - ko'rinishlar jadval ustunlari bilan bir xil;
  - shifokor rasmini yuklash, almashtirish va o'chirish.

Versiya: `{"version":"16.9","schema":24}`.

## 16.10-versiya: ro'yxatdan o'tish doim ochiq, chiroyli PDF, dori belgilari (migratsiya V25)

- **Ro'yxatdan o'tish hech qachon yopilmaydi.** Email ishlasa kod so'raladi. Email o'chiq bo'lsa yoki xat ketmasa, akkaunt darhol ochiladi va bemor tizimga kiradi; sabab adminga (Tizim → Email, xatolar jurnali) ko'rinadi. Email o'chiq paytida tasdiqlanmay qolgan akkauntlar kirishda o'zi faollashadi. `POST /api/auth/verify-email/resend` endi `{"activated": bool}` qaytaradi.
- **PDF dizayni (`PdfKit`):** har sahifada brend tasmasi (logotip, telefon, sayt), pastda manzil va "Sahifa 1 / N"; rangli sarlavha, ma'lumot kartochkasi, yashil jadval sarlavhasi, bo'lim chiziqlari, ajratilgan tashxis bloki, "Rp." retsept, imzo/muhr bloki. Chek, retsept/xulosa, ma'lumotnoma va tibbiy ko'chirma yangilandi.
- **Ma'lumotnoma QR-kodi** endi vektor (har qanday kattalikda tiniq, chop etilganda ham skanerlanadi), 104 pt, "Skanerlang" yozuvi va tekshiruv havolasi bilan.
- **Dori ichilganini belgilash:** `medication_intakes` jadvali, `PUT /api/appointments/medications/{id}/intakes` (`{date, time, taken}`, faqat bugun/kecha, jadvaldagi vaqt). Javobda `takenToday`, `takenTotal`, `dueTotal`.

Versiya: `{"version":"16.10","schema":25}`.

## 16.11-versiya: ma'lumotnoma tekshiruvi, hisoblar, kalendar, XKT-10, laborant bekor qilishi (migratsiya V26)

- **Ma'lumotnoma havolasi "topilmadi" xatosi tuzatildi.** PDF'dagi havola ustun chetida ikki qatorga bo'linardi va PDF ko'ruvchi faqat birinchi qatorni (kalitning yarmini) ochardi. Endi havola butunligicha bosiladigan annotatsiya (`Chunk.setAnchor`), kalit alohida qatorda. `GET /api/verify/{token}` katta-kichik harf va ortiqcha belgilarga chidamli; eski PDF'lardagi qisqa havola (kamida 8 belgi, yagona moslik) ham topiladi.
- **Tekshiruv javobi boyidi:** `state` (`VALID` / `UPCOMING` / `EXPIRED` / `REVOKED` / `NOT_FOUND`), `type`, `specialty`, `revokedAt`. Ism baribir qisqartirilgan, matn va tashxis yo'q.
- **Admin: ma'lumotnomalar** — `GET /api/admin/certificates?q=&state=ACTIVE|REVOKED&page=` (shu dunyo), `GET /api/admin/certificates/{id}/pdf`; admin bekor qilishi ham dunyo bo'yicha tekshiriladi.
- **Bemor hisobi:** `GET /api/appointments/invoices/{id}` — to'lovlar tarixi bilan (faqat o'z hisobi).
- **Kalendar obunasi:** kalendar nomi, tavsifi, rangi, `X-WR-TIMEZONE`; voqea sarlavhasida holat belgisi (🩺 / ⏳ / ✅), tavsifda shifokor, yo'nalish, xizmat, xona, bemor, telefon va boshqarish havolasi, to'liq manzil, `URL`, `CATEGORIES`, `TENTATIVE` holati; bemorga 1 kun va 2 soat oldin, shifokorga 15 daqiqa oldin eslatma.
- **XKT-10:** `icd10_codes.name_ru`, `name_en`; ~270 ta keng tarqalgan kod. Qidiruv kod (nuqtasiz ham: `j069`) va uch tildagi nom bo'yicha, kodi mos kelganlar birinchi; javobda `name` so'rov tilida va `nameUz/nameRu/nameEn`.
- **Laborant bekor qilishi:** `POST /api/lab/orders/{id}/cancel` (`{"reason"}`, majburiy), `GET /api/lab/orders/cancelled`. `clinical_orders.cancel_reason/cancelled_at/cancelled_by`; bemorga sababi bilan xabar, shifokor va bemor ro'yxatida sabab ko'rinadi, jurnalga yoziladi.

Versiya: `{"version":"16.11","schema":26}`.

## 16.13-versiya: qat'iy ro'yxatdan o'tish (migratsiya V28)

- **Telefon majburiy va faqat to'g'ri O'zbekiston raqami:** `common/Phones` — `+998` dan keyin operator yoki hudud kodi (20, 33, 50, 55, 77, 88, 9x, 6x, 7x), jami 12 raqam, "000 00 00" kabi soxta raqamlar rad etiladi. Bazada yagona ko'rinish: `+998 90 123 45 67`. DTO'larda `@UzPhone` (Bean Validation), servisda yana tekshiriladi.
- **Bitta raqam — bitta bemor:** `user/PatientContacts` + `UserRepository.patientPhoneTaken` (faqat raqamlar solishtiriladi, demo va haqiqiy dunyo alohida). Ro'yxatdan o'tish, registratura va bemor profili shu qoidadan o'tadi; band raqam telefon maydoni ostida aytiladi.
- **Ism va familiya:** `@PersonName` / `common/PersonNames` — kamida ikki so'z, faqat harflar (lotin, kirill, tutuq belgisi, chiziqcha).
- **V28:** mavjud raqamlar yagona ko'rinishga keltirildi (aniq aylantirsa bo'ladiganlari); qolganlari bemor profilini saqlaganda to'g'rilanadi.
- Testlar: `common/PhonesTest`, `Stage169IntegrationTest.patientPhoneMustBeValidAndBelongToOnePatient`.

## 16.12-versiya: ruxsatlar darhol, hech narsa yo'qolmaydi, sayt tashriflari, Telegram, Excel (migratsiya V27)

- **Ruxsatlar darhol kuchga kiradi:** admin xodimning ruxsatini o'zgartirsa, uning ochiq sahifasiga jonli `account` xabari boradi — menyu, tugmalar va sahifalar (masalan, "Ombor") qayta kirmasdan yo'qoladi. Backend ruxsatni avvalgidek har so'rovda bazadan tekshiradi; Telegram botida ham har bir tugma va buyruq rol + ruxsat bilan.
- **Laborant fayllari:** bir nechta fayl ketma-ket (buyurtma faqat oxirgisida yopiladi); yopilgan buyurtmaga 24 soat ichida fayl qo'shish mumkin (bemorga qayta xabar ketmaydi).
- **CRM:** yangi ro'yxatlar — `TOMORROW` (ertangi qabulni tasdiqlash qo'ng'irog'i) va `NEVER` (60 kun ichida ro'yxatdan o'tgan, lekin hech qayerga yozilmagan).
- **Hech narsa yo'qolmaydi:** shifokor "o'chirgan" tahlil fayli endi faqat yashiriladi (`lab_results.deleted_at/deleted_by`, `@SQLRestriction`), fayl omborda qoladi; admin `GET /api/admin/system/deleted-files`, `.../{id}/file`, `POST .../{id}/restore`. Jurnal ko'rinishi (`world_*.audit_log`) arxivni ham o'z ichiga oladi — "Jurnal" sahifasi va eksport butun tarixni ko'radi. Zaxira: endi 12 ta oylik nusxa ham saqlanadi (`KEEP_MONTHLY`).
- **To'liq nusxa bitta faylda:** `GET /api/admin/system/backups/full.zip` — eng oxirgi baza nusxasi, barcha yuklangan fayllar va tiklash yo'riqnomasi. `GET /api/admin/system` javobida `data` (bazadagi ma'lumotlar soni, oxirgi yuklab olingan vaqt).
- **Sayt tashriflari:** `POST /api/visits` (ochiq, anonim: brauzer identifikatorining xeshi, IP saqlanmaydi, botlar va "Do Not Track" sanalmaydi), `GET /api/admin/visits?days=` (admin yoki REPORTS). Jadval `site_visits`, 400 kundan eskisi tozalanadi.
- **Telegram:** bemorga dori eslatmasida "✅ Ichdim" tugmasi, `/dorilar`, `/tolovlar`; shifokorga "Tayyor tahlillar"; registratorga "Ertangi qabullar" (`/ertaga`), "Qo'ng'iroqlar" (CRM), "Kassa"; adminga "Hafta" va "Tizim".
- **Excel:** barcha eksportlar (rahbar hisoboti, hisobotlar, ish haqi, jurnal) endi chiroyli `.xlsx` — sarlavha va davr, yashil ustun sarlavhalari, yo'l-yo'l qatorlar, "Jami" qatori, raqam formati, qotirilgan sarlavha va filtr (`common/Xlsx`, tashqi kutubxonasiz).

Versiya: `{"version":"16.12","schema":27}`.
