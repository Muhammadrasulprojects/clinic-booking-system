-- 16.13: qat'iy telefon qoidasi. Bazadagi raqamlar yagona ko'rinishga keltiriladi: "+998 90 123 45 67".
-- Faqat aniq aylantirsa bo'ladiganlari o'zgaradi (9 raqam yoki 998 bilan 12 raqam). Qolganlariga tegilmaydi:
-- bunday bemor profilini keyingi safar saqlaganda to'g'ri raqam kiritishi so'raladi.

UPDATE users SET phone = NULL WHERE phone IS NOT NULL AND btrim(phone) = '';

WITH d AS (
    SELECT id, CASE WHEN length(x) = 9 THEN '998' || x ELSE x END AS n
    FROM (SELECT id, regexp_replace(phone, '[^0-9]', '', 'g') AS x FROM users WHERE phone IS NOT NULL) s
)
UPDATE users u
SET phone = '+998 ' || substr(d.n, 4, 2) || ' ' || substr(d.n, 6, 3) || ' '
            || substr(d.n, 9, 2) || ' ' || substr(d.n, 11, 2)
FROM d
WHERE u.id = d.id
  AND length(d.n) = 12
  AND d.n LIKE '998%';
