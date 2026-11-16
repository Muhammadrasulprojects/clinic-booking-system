-- Yangi rol: registrator
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check;
ALTER TABLE users ADD CONSTRAINT users_role_check
    CHECK (role IN ('PATIENT', 'DOCTOR', 'ADMIN', 'RECEPTIONIST'));

-- Shifokor qabul qiladigan xona (navbat ekranida ko'rsatiladi)
ALTER TABLE doctors ADD COLUMN room VARCHAR(20);

-- Shifokor ko'rsatadigan xizmatlar: har birining davomiyligi va narxi o'ziga xos
CREATE TABLE services (
    id               BIGSERIAL PRIMARY KEY,
    doctor_id        BIGINT         NOT NULL REFERENCES doctors (id) ON DELETE CASCADE,
    name             VARCHAR(150)   NOT NULL,
    duration_minutes INTEGER        NOT NULL CHECK (duration_minutes BETWEEN 5 AND 480),
    price            NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    active           BOOLEAN        NOT NULL DEFAULT TRUE
);

CREATE INDEX idx_services_doctor ON services (doctor_id);

-- Mavjud shifokorlarning har biriga standart xizmat
INSERT INTO services (doctor_id, name, duration_minutes, price)
SELECT id, 'Konsultatsiya', slot_minutes, 150000 FROM doctors;

ALTER TABLE appointments
    ADD COLUMN service_id    BIGINT REFERENCES services (id),
    ADD COLUMN service_name  VARCHAR(150),      -- yozilgan paytdagi nom va narx nusxasi:
    ADD COLUMN price         NUMERIC(12, 2),    -- keyin xizmat narxi o'zgarsa ham eski qabul o'zgarmaydi
    ADD COLUMN booked_by     BIGINT REFERENCES users (id),  -- registrator yozgan bo'lsa
    ADD COLUMN checked_in_at TIMESTAMP,         -- bemor klinikaga kelgan vaqt
    ADD COLUMN queue_number  INTEGER,           -- shu kungi navbat raqami
    ADD COLUMN called_at     TIMESTAMP;         -- shifokor chaqirgan vaqt

UPDATE appointments a
SET service_id = s.id, service_name = s.name, price = s.price
FROM services s
WHERE s.doctor_id = a.doctor_id;

-- Kunlik navbat raqamlari hisoblagichi. Raqam bitta atomik so'rov bilan olinadi
-- (INSERT ... ON CONFLICT DO UPDATE ... RETURNING), shuning uchun ikki bemorga bir xil raqam tushmaydi.
CREATE TABLE queue_counters (
    day         DATE PRIMARY KEY,
    last_number INTEGER NOT NULL
);

-- Navbat ekrani faqat bugun kelgan bemorlarni qidiradi
CREATE INDEX idx_appointments_queue ON appointments (start_at) WHERE checked_in_at IS NOT NULL;
