-- 19-bosqich: xizmat paketlari olib tashlandi.
-- Paket jadvallari o'chiriladi. Eski hisoblardagi "PACKAGE" usulidagi to'lovlar saqlanadi (chek va tarix to'g'ri chiqadi),
-- yangi to'lovda bu usulni tanlab bo'lmaydi. Audit jurnalidagi eski "paket" yozuvlari ham o'zgarmaydi.
DROP TABLE IF EXISTS package_usages;
DROP TABLE IF EXISTS package_payments;
DROP TABLE IF EXISTS patient_package_items;
DROP TABLE IF EXISTS patient_packages;
DROP TABLE IF EXISTS service_package_items;
DROP TABLE IF EXISTS service_packages;

-- Xodimlarga berilgan "PACKAGES" ruxsati endi yo'q. Bo'sh qator = "hech qanday ruxsat" (NULL emas:
-- NULL rol bo'yicha standart ruxsatlarni qaytarib berardi).
UPDATE users
SET permissions = array_to_string(array_remove(string_to_array(permissions, ','), 'PACKAGES'), ',')
WHERE permissions LIKE '%PACKAGES%';
