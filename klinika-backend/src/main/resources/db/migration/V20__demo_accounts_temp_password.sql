-- 16.1: demo akkauntlar, admin beradigan vaqtinchalik parol va klinika.uz -> baxamed.uz

-- demo: hamma kira oladigan namunaviy akkaunt (parol, email, 2FA, Telegram o'zgartirilmaydi)
ALTER TABLE users ADD COLUMN demo BOOLEAN NOT NULL DEFAULT FALSE;
-- Admin vaqtinchalik parol bergan: birinchi kirishda foydalanuvchi o'z parolini qo'yadi
ALTER TABLE users ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE;

-- Tizim o'zi yaratgan akkauntlar yangi domenga o'tadi (faqat shu ro'yxat; shu nomdagi akkaunt bo'lsa tegilmaydi)
UPDATE users u
   SET email = replace(u.email, '@klinika.uz', '@baxamed.uz')
 WHERE u.email IN ('admin@klinika.uz', 'registrator@klinika.uz', 'laborant@klinika.uz',
                   'aziz.karimov@klinika.uz', 'malika.yusupova@klinika.uz', 'bobur.rahimov@klinika.uz')
   AND NOT EXISTS (SELECT 1 FROM users x WHERE x.email = replace(u.email, '@klinika.uz', '@baxamed.uz'));

UPDATE users SET demo = TRUE
 WHERE email IN ('registrator@baxamed.uz', 'laborant@baxamed.uz',
                 'aziz.karimov@baxamed.uz', 'malika.yusupova@baxamed.uz', 'bobur.rahimov@baxamed.uz');
