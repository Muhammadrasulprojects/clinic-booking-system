-- 16.2: demo akkauntlar faqat to'rtta: Demo Bemor, Demo Shifokor, Demo Registrator, Demo Laborant.
-- Qolgan hamma akkauntlar oddiy (demo emas).

UPDATE users SET demo = FALSE;

-- Demo shifokor: avvalgi demo kardiolog (jadvali va xizmatlari bilan) yangi nom va manzilga o'tadi
UPDATE users u SET email = 'shifokor@baxamed.uz'
 WHERE u.email = 'aziz.karimov@baxamed.uz'
   AND NOT EXISTS (SELECT 1 FROM users x WHERE x.email = 'shifokor@baxamed.uz');

UPDATE users SET full_name = 'Demo Bemor', demo = TRUE WHERE email = 'bemor@baxamed.uz';
UPDATE users SET full_name = 'Demo Shifokor', demo = TRUE WHERE email = 'shifokor@baxamed.uz' AND role = 'DOCTOR';
UPDATE users SET full_name = 'Demo Registrator', demo = TRUE WHERE email = 'registrator@baxamed.uz' AND role = 'RECEPTIONIST';
UPDATE users SET full_name = 'Demo Laborant', demo = TRUE WHERE email = 'laborant@baxamed.uz' AND role = 'LABORANT';
