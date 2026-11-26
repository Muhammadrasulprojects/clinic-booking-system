-- 7-bosqich: tezlik uchun indekslar va standart mutaxassisliklarni bo'limlarga biriktirish.
-- Indekslar ko'p o'qiladigan so'rovlar EXPLAIN bilan tekshirib tanlangan (README, "Tezlik" bo'limi).

-- Davr bo'yicha hisobotlar (statistika, moliya, rahbar hisoboti): faqat start_at bo'yicha oraliq.
-- Mavjud (doctor_id, start_at) va (patient_id, start_at) indekslari shifokorsiz/bemorsiz oraliqqa yaramaydi.
CREATE INDEX IF NOT EXISTS idx_appointments_start_status ON appointments (start_at, status);

-- CRM konversiyasi: aloqadan keyin qabul yaratilganmi
CREATE INDEX IF NOT EXISTS idx_appointments_patient_created ON appointments (patient_id, created_at);

-- Paketlar: bemor paketlari ro'yxati, hisobga mos paket qidirish, smena hisobotidagi paket sotuvlari
CREATE INDEX IF NOT EXISTS idx_patient_package_items_package ON patient_package_items (patient_package_id);
CREATE INDEX IF NOT EXISTS idx_package_payments_package ON package_payments (patient_package_id);
CREATE INDEX IF NOT EXISTS idx_package_payments_paid_at ON package_payments (paid_at);
CREATE INDEX IF NOT EXISTS idx_package_usages_item ON package_usages (patient_package_item_id);

-- Promo va do'st taklifi: davr hisobotlari, bemorning shaxsiy kuponlari, taklif qilinganlar
CREATE INDEX IF NOT EXISTS idx_promo_redemptions_created ON promo_redemptions (created_at);
CREATE INDEX IF NOT EXISTS idx_promo_codes_owner ON promo_codes (owner_patient_id) WHERE owner_patient_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_users_referred_by ON users (referred_by) WHERE referred_by IS NOT NULL;

-- CRM: davr bo'yicha aloqalar; yangi bemorlar (rol + ro'yxatdan o'tgan sana)
CREATE INDEX IF NOT EXISTS idx_crm_contacts_created ON crm_contacts (created_at);
CREATE INDEX IF NOT EXISTS idx_users_role_created ON users (role, created_at);

-- Ombor: qabul bo'yicha dori berilganmi (har retseptda tekshiriladi)
CREATE INDEX IF NOT EXISTS idx_stock_movements_appointment ON stock_movements (appointment_id) WHERE appointment_id IS NOT NULL;

-- Shifokor ekranlari: shifokorning qayta qabul va buyurtmalari, tibbiy yozuvlari
CREATE INDEX IF NOT EXISTS idx_follow_ups_doctor ON follow_ups (doctor_id);
CREATE INDEX IF NOT EXISTS idx_clinical_orders_doctor ON clinical_orders (doctor_id);
CREATE INDEX IF NOT EXISTS idx_medical_records_doctor ON medical_records (doctor_id);
CREATE INDEX IF NOT EXISTS idx_lab_results_order ON lab_results (order_id) WHERE order_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_lab_values_appointment ON lab_values (appointment_id) WHERE appointment_id IS NOT NULL;

-- Yo'llanmalar: mutaxassislik bo'yicha ochiq yo'llanmalar
CREATE INDEX IF NOT EXISTS idx_referrals_specialty ON referrals (to_specialty_id, created_at DESC);

-- Standart mutaxassisliklarni (V2) bo'limlarga biriktiramiz. Admin allaqachon biriktirganlariga tegmaymiz.
UPDATE specialties s SET department_id = d.id
FROM departments d
WHERE s.department_id IS NULL
  AND ((s.name IN ('Terapevt', 'Kardiolog', 'Nevrolog', 'Dermatolog', 'Oftalmolog') AND d.name = 'Terapiya va umumiy')
    OR (s.name = 'Stomatolog' AND d.name = 'Jarrohlik va ortopediya')
    OR (s.name = 'Pediatr' AND d.name = 'Ayollar va bolalar'));
