-- ============ Foydalanuvchi: til va Telegram ============
ALTER TABLE users ADD COLUMN lang VARCHAR(2) NOT NULL DEFAULT 'uz' CHECK (lang IN ('uz', 'ru'));
ALTER TABLE users ADD COLUMN telegram_chat_id BIGINT UNIQUE;                -- bot bilan bog'langan chat
ALTER TABLE users ADD COLUMN telegram_link_code VARCHAR(40) UNIQUE;         -- bir martalik bog'lash kodi
ALTER TABLE users ADD COLUMN telegram_link_expires_at TIMESTAMP;

-- ============ Oila a'zolari: bitta akkauntdan farzand yoki ota-onani yozish ============
CREATE TABLE family_members (
    id         BIGSERIAL PRIMARY KEY,
    owner_id   BIGINT       NOT NULL REFERENCES users (id),
    full_name  VARCHAR(150) NOT NULL,
    birth_date DATE         NOT NULL,
    relation   VARCHAR(20)  NOT NULL CHECK (relation IN ('CHILD', 'PARENT', 'SPOUSE', 'OTHER')),
    created_at TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX idx_family_members_owner ON family_members (owner_id);

-- NULL: akkaunt egasining o'zi keladi
ALTER TABLE appointments ADD COLUMN family_member_id BIGINT REFERENCES family_members (id);
CREATE INDEX idx_appointments_family_member ON appointments (family_member_id);

-- ============ Kutish ro'yxati ============
CREATE TABLE waitlist_entries (
    id          BIGSERIAL PRIMARY KEY,
    patient_id  BIGINT      NOT NULL REFERENCES users (id),
    doctor_id   BIGINT      NOT NULL REFERENCES doctors (id),
    wanted_date DATE        NOT NULL,
    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'FULFILLED', 'CANCELLED')),
    notified_at TIMESTAMP,                 -- oxirgi marta "vaqt bo'shadi" xabari yuborilgan vaqt
    created_at  TIMESTAMP   NOT NULL DEFAULT now()
);

-- Bitta bemor bitta shifokorning bitta kuniga faqat bir marta kutishga yoziladi
CREATE UNIQUE INDEX uq_waitlist_active ON waitlist_entries (patient_id, doctor_id, wanted_date)
    WHERE status = 'ACTIVE';
CREATE INDEX idx_waitlist_doctor_date ON waitlist_entries (doctor_id, wanted_date) WHERE status = 'ACTIVE';

-- ============ Tahlil natijalari: fayl o'zi omborda (MinIO), bu yerda faqat ma'lumoti ============
CREATE TABLE lab_results (
    id               BIGSERIAL PRIMARY KEY,
    patient_id       BIGINT       NOT NULL REFERENCES users (id),
    family_member_id BIGINT       REFERENCES family_members (id),
    appointment_id   BIGINT       NOT NULL REFERENCES appointments (id),
    title            VARCHAR(150) NOT NULL,
    file_name        VARCHAR(255) NOT NULL,
    content_type     VARCHAR(100) NOT NULL,
    size_bytes       BIGINT       NOT NULL,
    storage_key      VARCHAR(255) NOT NULL UNIQUE,
    uploaded_by      BIGINT       NOT NULL REFERENCES users (id),
    uploaded_by_name VARCHAR(150) NOT NULL,
    created_at       TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX idx_lab_results_patient ON lab_results (patient_id);

-- ============ Tibbiy karta tuzatishlari: 24 soatdan keyin eski nusxa saqlanadi ============
CREATE TABLE medical_record_revisions (
    id             BIGSERIAL PRIMARY KEY,
    record_id      BIGINT       NOT NULL REFERENCES medical_records (id) ON DELETE CASCADE,
    edited_by_name VARCHAR(150) NOT NULL,
    reason         VARCHAR(500) NOT NULL,
    snapshot       TEXT         NOT NULL,      -- tuzatishdan OLDINGI holat, JSON
    created_at     TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX idx_record_revisions_record ON medical_record_revisions (record_id);

-- ============ Audit jurnali: kim, qachon, nima qildi. Yozuvlar o'zgartirilmaydi va o'chirilmaydi ============
CREATE TABLE audit_log (
    id          BIGSERIAL PRIMARY KEY,
    actor_id    BIGINT,
    actor_name  VARCHAR(255) NOT NULL,         -- email; tizim vazifalari uchun "system"
    actor_role  VARCHAR(20),
    action      VARCHAR(40)  NOT NULL,
    entity_type VARCHAR(40),
    entity_id   BIGINT,
    details     VARCHAR(500),
    created_at  TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_log_created ON audit_log (created_at DESC);
CREATE INDEX idx_audit_log_action ON audit_log (action);
