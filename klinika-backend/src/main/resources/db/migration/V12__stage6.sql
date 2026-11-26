-- ============ 6-bosqich ============

-- 1) Ish jadvali / ta'til so'rovlari: shifokor so'raydi, admin tasdiqlaydi
CREATE TABLE change_requests (
    id               BIGSERIAL PRIMARY KEY,
    doctor_id        BIGINT       NOT NULL REFERENCES doctors (id) ON DELETE CASCADE,
    type             VARCHAR(20)  NOT NULL CHECK (type IN ('SCHEDULE', 'TIME_OFF')),
    days_json        TEXT,
    start_date       DATE,
    end_date         DATE,
    reason           VARCHAR(200),
    status           VARCHAR(20)  NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    decided_by       BIGINT,
    decided_by_name  VARCHAR(150),
    decided_at       TIMESTAMP,
    decision_note    VARCHAR(300),
    created_at       TIMESTAMP    NOT NULL DEFAULT now(),
    CONSTRAINT chk_change_request_payload CHECK (
        (type = 'SCHEDULE' AND days_json IS NOT NULL) OR
        (type = 'TIME_OFF' AND start_date IS NOT NULL AND end_date IS NOT NULL AND end_date >= start_date))
);
CREATE INDEX idx_change_requests_status ON change_requests (status, created_at);
CREATE INDEX idx_change_requests_doctor ON change_requests (doctor_id, created_at DESC);

-- 2) Sog'liq profili: qon guruhi, allergiyalar, surunkali kasalliklar (har bir kishi uchun alohida)
CREATE TABLE health_profiles (
    id                  BIGSERIAL PRIMARY KEY,
    owner_id            BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    family_member_id    BIGINT REFERENCES family_members (id) ON DELETE CASCADE,
    birth_date          DATE,
    gender              VARCHAR(10) CHECK (gender IN ('MALE', 'FEMALE')),
    blood_group         VARCHAR(3)  CHECK (blood_group IN ('O', 'A', 'B', 'AB')),
    rh                  VARCHAR(10) CHECK (rh IN ('POSITIVE', 'NEGATIVE')),
    height_cm           INT         CHECK (height_cm IS NULL OR height_cm BETWEEN 30 AND 260),
    weight_kg           NUMERIC(5, 1) CHECK (weight_kg IS NULL OR weight_kg BETWEEN 1 AND 500),
    allergies           TEXT,
    chronic_conditions  TEXT,
    current_medications TEXT,
    notes               TEXT,
    updated_by          BIGINT,
    updated_at          TIMESTAMP   NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_health_profile_person ON health_profiles (owner_id, COALESCE(family_member_id, 0));

-- 3) Ma'lumotnomalar (spravka): QR orqali haqiqiyligi tekshiriladi
CREATE SEQUENCE certificate_number_seq START 1;

CREATE TABLE certificates (
    id               BIGSERIAL PRIMARY KEY,
    number           VARCHAR(30)  NOT NULL UNIQUE,
    token            VARCHAR(40)  NOT NULL UNIQUE,
    appointment_id   BIGINT       NOT NULL REFERENCES appointments (id),
    patient_id       BIGINT       NOT NULL REFERENCES users (id),
    family_member_id BIGINT REFERENCES family_members (id),
    doctor_id        BIGINT       NOT NULL REFERENCES doctors (id),
    type             VARCHAR(20)  NOT NULL CHECK (type IN ('VISIT', 'SICK_LEAVE', 'HEALTHY', 'CUSTOM')),
    person_name      VARCHAR(150) NOT NULL,
    doctor_name      VARCHAR(150) NOT NULL,
    specialty        VARCHAR(100),
    title            VARCHAR(150) NOT NULL,
    body             TEXT         NOT NULL,
    valid_from       DATE,
    valid_to         DATE,
    issued_at        TIMESTAMP    NOT NULL DEFAULT now(),
    revoked_at       TIMESTAMP,
    revoked_reason   VARCHAR(200),
    CONSTRAINT chk_certificate_period CHECK (valid_to IS NULL OR valid_from IS NULL OR valid_to >= valid_from)
);
CREATE INDEX idx_certificates_patient ON certificates (patient_id, issued_at DESC);
CREATE INDEX idx_certificates_appointment ON certificates (appointment_id);

-- 4) Bo'limlar va yo'llanmalar (shifokor bemorni boshqa mutaxassisga yo'naltiradi)
CREATE TABLE departments (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(300),
    sort_order  INT          NOT NULL DEFAULT 0
);
ALTER TABLE specialties ADD COLUMN department_id BIGINT REFERENCES departments (id) ON DELETE SET NULL;

INSERT INTO departments (name, sort_order) VALUES ('Terapiya va umumiy', 1), ('Jarrohlik va ortopediya', 2), ('Ayollar va bolalar', 3), ('Diagnostika', 4);

CREATE TABLE referrals (
    id               BIGSERIAL PRIMARY KEY,
    appointment_id   BIGINT       NOT NULL REFERENCES appointments (id),
    patient_id       BIGINT       NOT NULL REFERENCES users (id),
    family_member_id BIGINT REFERENCES family_members (id),
    from_doctor_id   BIGINT       NOT NULL REFERENCES doctors (id),
    to_specialty_id  BIGINT       NOT NULL REFERENCES specialties (id),
    to_doctor_id     BIGINT REFERENCES doctors (id),
    reason           VARCHAR(500) NOT NULL,
    urgent           BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at       TIMESTAMP    NOT NULL DEFAULT now(),
    cancelled_at     TIMESTAMP
);
CREATE INDEX idx_referrals_patient ON referrals (patient_id, created_at DESC);
CREATE INDEX idx_referrals_appointment ON referrals (appointment_id);

-- 5) Xizmat paketlari va abonementlar
CREATE TABLE service_packages (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(150)   NOT NULL UNIQUE,
    description VARCHAR(500),
    price       NUMERIC(12, 2) NOT NULL CHECK (price > 0),
    valid_days  INT            NOT NULL DEFAULT 180 CHECK (valid_days BETWEEN 1 AND 1095),
    active      BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP      NOT NULL DEFAULT now()
);

CREATE TABLE service_package_items (
    id         BIGSERIAL PRIMARY KEY,
    package_id BIGINT NOT NULL REFERENCES service_packages (id) ON DELETE CASCADE,
    service_id BIGINT NOT NULL REFERENCES services (id),
    quantity   INT    NOT NULL CHECK (quantity BETWEEN 1 AND 100),
    UNIQUE (package_id, service_id)
);

-- Sotilgan paket: nom va narx sotuv paytida muzlatiladi
CREATE TABLE patient_packages (
    id               BIGSERIAL PRIMARY KEY,
    package_id       BIGINT         REFERENCES service_packages (id) ON DELETE SET NULL,
    name             VARCHAR(150)   NOT NULL,
    patient_id       BIGINT         NOT NULL REFERENCES users (id),
    family_member_id BIGINT         REFERENCES family_members (id),
    price            NUMERIC(12, 2) NOT NULL,
    purchased_at     TIMESTAMP      NOT NULL DEFAULT now(),
    expires_on       DATE           NOT NULL,
    status           VARCHAR(10)    NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'REFUNDED')),
    sold_by          BIGINT         NOT NULL,
    sold_by_name     VARCHAR(150)   NOT NULL
);
CREATE INDEX idx_patient_packages_patient ON patient_packages (patient_id, purchased_at DESC);

CREATE TABLE patient_package_items (
    id                 BIGSERIAL PRIMARY KEY,
    patient_package_id BIGINT       NOT NULL REFERENCES patient_packages (id) ON DELETE CASCADE,
    service_id         BIGINT       NOT NULL REFERENCES services (id),
    service_name       VARCHAR(150) NOT NULL,
    total              INT          NOT NULL CHECK (total >= 0),
    used               INT          NOT NULL DEFAULT 0,
    CONSTRAINT chk_patient_package_used CHECK (used >= 0 AND used <= total)
);

-- Paket sotuvi bo'yicha pul harakati (qaytarish: manfiy). Smena kassasiga kiradi.
CREATE TABLE package_payments (
    id                 BIGSERIAL PRIMARY KEY,
    patient_package_id BIGINT         NOT NULL REFERENCES patient_packages (id),
    amount             NUMERIC(12, 2) NOT NULL CHECK (amount <> 0),
    method             VARCHAR(10)    NOT NULL CHECK (method IN ('CASH', 'CARD', 'TRANSFER')),
    shift_id           BIGINT         REFERENCES cash_shifts (id),
    paid_at            TIMESTAMP      NOT NULL DEFAULT now(),
    received_by        BIGINT         NOT NULL,
    note               VARCHAR(200)
);
CREATE INDEX idx_package_payments_shift ON package_payments (shift_id);

-- Paket hisobga qo'llanganda: shu xizmat bo'yicha hisobga PACKAGE usulidagi to'lov yoziladi (tushum shu paytda tan olinadi)
ALTER TABLE payments DROP CONSTRAINT payments_method_check;
ALTER TABLE payments ADD CONSTRAINT payments_method_check CHECK (method IN ('CASH', 'CARD', 'TRANSFER', 'PACKAGE'));

CREATE TABLE package_usages (
    id                      BIGSERIAL PRIMARY KEY,
    patient_package_item_id BIGINT    NOT NULL REFERENCES patient_package_items (id),
    invoice_id              BIGINT    NOT NULL UNIQUE REFERENCES invoices (id),
    used_at                 TIMESTAMP NOT NULL DEFAULT now()
);

-- 6) Promo-kodlar, chegirmalar va "do'stingni chaqir"
CREATE TABLE promo_codes (
    id               BIGSERIAL PRIMARY KEY,
    code             VARCHAR(30)    NOT NULL UNIQUE,
    description      VARCHAR(200),
    kind             VARCHAR(10)    NOT NULL CHECK (kind IN ('PERCENT', 'FIXED')),
    value            NUMERIC(12, 2) NOT NULL CHECK (value > 0),
    min_amount       NUMERIC(12, 2) NOT NULL DEFAULT 0,
    max_discount     NUMERIC(12, 2),
    valid_from       DATE,
    valid_to         DATE,
    max_uses         INT,
    used_count       INT            NOT NULL DEFAULT 0,
    once_per_patient BOOLEAN        NOT NULL DEFAULT TRUE,
    owner_patient_id BIGINT         REFERENCES users (id),
    source           VARCHAR(20)    NOT NULL DEFAULT 'MANUAL' CHECK (source IN ('MANUAL', 'REFERRAL_INVITER', 'REFERRAL_INVITEE')),
    active           BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMP      NOT NULL DEFAULT now(),
    CONSTRAINT chk_promo_percent CHECK (kind <> 'PERCENT' OR value <= 100)
);

CREATE TABLE promo_redemptions (
    id         BIGSERIAL PRIMARY KEY,
    promo_id   BIGINT         NOT NULL REFERENCES promo_codes (id),
    invoice_id BIGINT         NOT NULL UNIQUE REFERENCES invoices (id),
    patient_id BIGINT         NOT NULL REFERENCES users (id),
    discount   NUMERIC(12, 2) NOT NULL,
    created_at TIMESTAMP      NOT NULL DEFAULT now()
);
CREATE INDEX idx_promo_redemptions_promo ON promo_redemptions (promo_id, patient_id);

ALTER TABLE users ADD COLUMN referral_code VARCHAR(12) UNIQUE;
ALTER TABLE users ADD COLUMN referred_by BIGINT REFERENCES users (id);

-- 7) CRM: bemor bilan aloqa jurnali
CREATE TABLE crm_contacts (
    id               BIGSERIAL PRIMARY KEY,
    patient_id       BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    channel          VARCHAR(10)  NOT NULL CHECK (channel IN ('CALL', 'TELEGRAM', 'VISIT', 'NOTE')),
    outcome          VARCHAR(10)  NOT NULL CHECK (outcome IN ('REACHED', 'NO_ANSWER', 'BOOKED', 'DECLINED', 'LATER', 'NOTE')),
    reason           VARCHAR(20),
    note             VARCHAR(500),
    next_contact_on  DATE,
    created_by       BIGINT       NOT NULL,
    created_by_name  VARCHAR(150) NOT NULL,
    created_at       TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX idx_crm_contacts_patient ON crm_contacts (patient_id, created_at DESC);
