# Shifo klinikasi — shifokor qabuliga onlayn yozilish tizimi

Bemor shifokorni tanlab, bo'sh vaqtni kalendardan belgilaydi va qabulga yoziladi. Shifokor o'z jadvali va
qabullarini boshqaradi, admin esa shifokorlar, mutaxassisliklar va barcha qabullarni nazorat qiladi.

![Arxitektura](docs/architecture.png)

## Imkoniyatlar

**Mehmon:** klinika haqida ma'lumot, shifokorlar ro'yxati (mutaxassislik bo'yicha filtr, ism bo'yicha qidiruv),
shifokor profili va ish kunlari.

**Bemor:** kalendardan bo'sh vaqtni tanlab yozilish, "Mening qabullarim" (kelgusi va o'tgan),
qabulni bekor qilish (kamida 2 soat oldin), profilni tahrirlash.

**Shifokor:** bugungi, ertangi va haftalik qabullar, qabulni tasdiqlash yoki "o'tkazildi"/"kelmadi" deb belgilash,
haftalik ish jadvalini belgilash.

**Admin:** shifokorlarni qo'shish, tahrirlash va faolsizlantirish, mutaxassisliklarni boshqarish,
barcha qabullarni sana, shifokor va holat bo'yicha filtrlash.

## Texnologiyalar

| Qism     | Stek                                                                                   |
|----------|----------------------------------------------------------------------------------------|
| Backend  | Java 21, Spring Boot 3, Spring Security (JWT), Spring Data JPA, Flyway, Swagger/OpenAPI |
| Baza     | PostgreSQL 16                                                                           |
| Frontend | React 18, React Router, Vite, oddiy CSS                                                 |
| Testlar  | JUnit 5, Testcontainers (haqiqiy PostgreSQL bilan integratsion testlar)                 |
| Muhit    | Docker, Docker Compose                                                                  |

## Muhim texnik yechimlar

**Ikki marta band qilishning oldini olish.** Faqat kod darajasidagi tekshiruv bir vaqtda kelgan ikki so'rovni
to'xtata olmaydi: ikkalasi ham vaqtni "bo'sh" deb ko'radi. Shuning uchun asosiy himoya PostgreSQL'ning
`EXCLUDE USING gist` cheklovida: bitta shifokorda bekor qilinmagan ikki qabulning vaqt oraliqlari kesisha
olmaydi. Integratsion test 8 ta parallel so'rov yuboradi va faqat bittasi muvaffaqiyatli bo'lishini tekshiradi.

**Bo'sh vaqtlar hisoblanadi, saqlanmaydi.** Shifokorning ish jadvali bo'yicha barcha slotlardan band qilingan va
o'tib ketgan vaqtlar olib tashlanadi.

**Vaqt zonasi.** Barcha vaqt qoidalari (o'tgan vaqtga yozilmaslik, 2 soat oldin bekor qilish) klinika vaqti
(`Asia/Tashkent`) bo'yicha `Clock` orqali hisoblanadi.

**Xavfsizlik.** Stateless JWT autentifikatsiya, rolga qarab ruxsat (PATIENT, DOCTOR, ADMIN), BCrypt parollar.
Bemor faqat o'z qabullarini, shifokor faqat o'ziga yozilgan qabullarni ko'radi.

**Yagona xato formati.** Barcha xatolar (400, 401, 403, 404, 409, 500) bir xil JSON ko'rinishida qaytadi,
frontend ularni maydon ostida yoki xabar sifatida ko'rsatadi.

## Ishga tushirish

Kerak: Docker Desktop va Node.js 18+.

```bash
# 1-terminal: backend va baza
cd klinika-backend
docker compose up --build

# 2-terminal: frontend
cd klinika-frontend
npm install
npm run dev
```

- Sayt: http://localhost:5173
- API hujjatlari (Swagger): http://localhost:8080/swagger-ui.html

### Sinov akkauntlari

| Rol      | Email                   | Parol       |
|----------|-------------------------|-------------|
| Admin    | admin@klinika.uz        | Admin12345  |
| Shifokor | aziz.karimov@klinika.uz | Doctor12345 |

Bemor akkauntini saytda ro'yxatdan o'tib yarating.

## Loyiha tuzilishi

```
klinika-backend/    Spring Boot API (batafsil: klinika-backend/README.md)
klinika-frontend/   React ilova (batafsil: klinika-frontend/README.md)
docs/               arxitektura sxemasi va skrinshotlar
```

## Skrinshotlar

| Shifokor profili va qabulga yozilish | Shifokor paneli |
|---|---|
| ![Qabulga yozilish](docs/screenshots/booking.png) | ![Shifokor paneli](docs/screenshots/doctor.png) |
