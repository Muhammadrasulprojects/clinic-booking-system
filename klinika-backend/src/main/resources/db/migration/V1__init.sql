-- Vaqt oraliqlari kesishmasini baza darajasida taqiqlash uchun kerak
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name     VARCHAR(150) NOT NULL,
    phone         VARCHAR(30),
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('PATIENT', 'DOCTOR', 'ADMIN')),
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE TABLE specialties (
    id   BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE
);

CREATE TABLE doctors (
    id               BIGSERIAL PRIMARY KEY,
    user_id          BIGINT  NOT NULL UNIQUE REFERENCES users (id),
    specialty_id     BIGINT  NOT NULL REFERENCES specialties (id),
    bio              TEXT,
    experience_years INTEGER NOT NULL DEFAULT 0 CHECK (experience_years >= 0),
    photo_url        VARCHAR(500),
    slot_minutes     INTEGER NOT NULL DEFAULT 30 CHECK (slot_minutes BETWEEN 10 AND 240),
    active           BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE INDEX idx_doctors_specialty ON doctors (specialty_id);

CREATE TABLE working_hours (
    id          BIGSERIAL PRIMARY KEY,
    doctor_id   BIGINT      NOT NULL REFERENCES doctors (id) ON DELETE CASCADE,
    day_of_week VARCHAR(10) NOT NULL CHECK (day_of_week IN
        ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')),
    start_time  TIME        NOT NULL,
    end_time    TIME        NOT NULL,
    CONSTRAINT chk_working_hours_range CHECK (end_time > start_time),
    CONSTRAINT uq_working_hours_day UNIQUE (doctor_id, day_of_week)
);

CREATE TABLE appointments (
    id         BIGSERIAL PRIMARY KEY,
    patient_id BIGINT      NOT NULL REFERENCES users (id),
    doctor_id  BIGINT      NOT NULL REFERENCES doctors (id),
    start_at   TIMESTAMP   NOT NULL,
    end_at     TIMESTAMP   NOT NULL,
    status     VARCHAR(20) NOT NULL CHECK (status IN
        ('PENDING', 'CONFIRMED', 'COMPLETED', 'CANCELLED', 'NO_SHOW')),
    created_at TIMESTAMP   NOT NULL DEFAULT now(),
    CONSTRAINT chk_appointment_range CHECK (end_at > start_at),
    -- Asosiy himoya: bitta shifokorda bekor qilinmagan ikki qabul vaqt bo'yicha kesisha olmaydi.
    -- Ikki so'rov bir vaqtda kelsa ham, baza ulardan faqat bittasini qabul qiladi.
    CONSTRAINT no_overlapping_appointments EXCLUDE USING gist (
        doctor_id WITH =,
        tsrange(start_at, end_at, '[)') WITH &&
    ) WHERE (status <> 'CANCELLED')
);

CREATE INDEX idx_appointments_patient_start ON appointments (patient_id, start_at);
CREATE INDEX idx_appointments_doctor_start  ON appointments (doctor_id, start_at);
CREATE INDEX idx_appointments_status        ON appointments (status);
