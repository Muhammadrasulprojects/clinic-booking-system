-- Bemorning shifokorga bahosi. Har bir o'tkazilgan qabul uchun ko'pi bilan bitta baho.
CREATE TABLE reviews (
    id             BIGSERIAL PRIMARY KEY,
    appointment_id BIGINT        NOT NULL UNIQUE REFERENCES appointments (id),
    doctor_id      BIGINT        NOT NULL REFERENCES doctors (id),
    patient_id     BIGINT        NOT NULL REFERENCES users (id),
    rating         INTEGER       NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment        VARCHAR(1000),
    created_at     TIMESTAMP     NOT NULL DEFAULT now()
);

CREATE INDEX idx_reviews_doctor ON reviews (doctor_id, created_at DESC);

-- Eslatma xati yuborilgan vaqt: bir qabulga ikki marta eslatma ketmasligi uchun
ALTER TABLE appointments ADD COLUMN reminder_sent_at TIMESTAMP;

-- Eslatma vazifasi faqat hali eslatilmagan faol qabullarni qidiradi: qisman indeks
CREATE INDEX idx_appointments_reminder ON appointments (start_at)
    WHERE reminder_sent_at IS NULL AND status IN ('PENDING', 'CONFIRMED');
