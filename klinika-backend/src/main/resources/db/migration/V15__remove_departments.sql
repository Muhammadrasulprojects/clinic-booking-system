-- Bo'limlar funksiyasi olib tashlandi: mutaxassisliklar endi guruhlanmaydi.
-- Mutaxassisliklar, shifokorlar va yo'llanmalar o'zgarishsiz qoladi.
ALTER TABLE specialties DROP COLUMN IF EXISTS department_id;
DROP TABLE IF EXISTS departments;
