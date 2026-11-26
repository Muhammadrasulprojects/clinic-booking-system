-- 8-bosqich: ingliz tili. Foydalanuvchi tili (email/Telegram xabarlari shu tilda) endi uz, ru yoki en.
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_lang_check;
ALTER TABLE users ADD CONSTRAINT users_lang_check CHECK (lang IN ('uz', 'ru', 'en'));

-- Ma'lumotnoma qaysi tilda berilgan: PDF sarlavhalari ham shu tilda chiqadi
ALTER TABLE certificates ADD COLUMN lang VARCHAR(2) NOT NULL DEFAULT 'uz' CHECK (lang IN ('uz', 'ru', 'en'));
