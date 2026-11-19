-- Retsept: dori ichish rejasi uchun tuzilgan maydonlar
ALTER TABLE prescription_items
    ADD COLUMN times_per_day INT CHECK (times_per_day BETWEEN 1 AND 6),
    ADD COLUMN days          INT CHECK (days BETWEEN 1 AND 365);

-- ============ Kassa smenasi va qaytarish ============
-- Qaytarish = manfiy to'lov: tushum, kassa va ish haqi hisobotlari o'zgarishsiz to'g'ri chiqadi
ALTER TABLE payments DROP CONSTRAINT IF EXISTS payments_amount_check;
ALTER TABLE payments ADD CONSTRAINT payments_amount_nonzero CHECK (amount <> 0);
ALTER TABLE payments ADD COLUMN note VARCHAR(300);
ALTER TABLE payments ADD COLUMN shift_id BIGINT;

CREATE TABLE cash_shifts (
    id            BIGSERIAL PRIMARY KEY,
    cashier_id    BIGINT         NOT NULL REFERENCES users (id),
    cashier_name  VARCHAR(150)   NOT NULL,
    opened_at     TIMESTAMP      NOT NULL,
    opening_cash  NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (opening_cash >= 0),
    closed_at     TIMESTAMP,
    expected_cash NUMERIC(12, 2),
    counted_cash  NUMERIC(12, 2) CHECK (counted_cash >= 0),
    note          VARCHAR(300),
    status        VARCHAR(8)     NOT NULL CHECK (status IN ('OPEN', 'CLOSED'))
);
-- Bitta kassirda bir vaqtda faqat bitta ochiq smena
CREATE UNIQUE INDEX uq_cash_shift_open ON cash_shifts (cashier_id) WHERE status = 'OPEN';
ALTER TABLE payments ADD CONSTRAINT fk_payments_shift FOREIGN KEY (shift_id) REFERENCES cash_shifts (id);
CREATE INDEX idx_payments_shift ON payments (shift_id);

-- ============ Dori ichish eslatmasi ============
CREATE TABLE medication_plans (
    id               BIGSERIAL PRIMARY KEY,
    record_id        BIGINT       NOT NULL REFERENCES medical_records (id),
    appointment_id   BIGINT       NOT NULL REFERENCES appointments (id),
    patient_id       BIGINT       NOT NULL REFERENCES users (id),
    family_member_id BIGINT       REFERENCES family_members (id),
    drug_name        VARCHAR(150) NOT NULL,
    dosage           VARCHAR(100),
    times            VARCHAR(60)  NOT NULL,                     -- "08:00,14:00,20:00"
    start_date       DATE         NOT NULL,
    end_date         DATE         NOT NULL,
    enabled          BOOLEAN      NOT NULL DEFAULT TRUE,
    last_sent_at     TIMESTAMP,
    CONSTRAINT chk_plan_dates CHECK (end_date >= start_date)
);
CREATE INDEX idx_plans_patient ON medication_plans (patient_id, end_date);
CREATE INDEX idx_plans_active ON medication_plans (end_date) WHERE enabled;

-- ============ Bemor va shifokor yozishmasi ============
CREATE TABLE chat_messages (
    id             BIGSERIAL PRIMARY KEY,
    appointment_id BIGINT        NOT NULL REFERENCES appointments (id),
    sender_id      BIGINT        NOT NULL REFERENCES users (id),
    from_doctor    BOOLEAN       NOT NULL,
    body           VARCHAR(1000) NOT NULL,
    created_at     TIMESTAMP     NOT NULL DEFAULT now(),
    read_at        TIMESTAMP
);
CREATE INDEX idx_chat_appointment ON chat_messages (appointment_id, id);

-- ============ Tahlil natijalari jadval ko'rinishida ============
CREATE TABLE lab_values (
    id               BIGSERIAL PRIMARY KEY,
    order_id         BIGINT       NOT NULL REFERENCES clinical_orders (id),
    appointment_id   BIGINT       NOT NULL REFERENCES appointments (id),
    patient_id       BIGINT       NOT NULL REFERENCES users (id),
    family_member_id BIGINT       REFERENCES family_members (id),
    name             VARCHAR(100) NOT NULL,
    value            NUMERIC(14, 4),
    text_value       VARCHAR(100),
    unit             VARCHAR(30),
    ref_min          NUMERIC(14, 4),
    ref_max          NUMERIC(14, 4),
    flag             VARCHAR(8) CHECK (flag IN ('LOW', 'NORMAL', 'HIGH')),
    sort_order       INT          NOT NULL DEFAULT 0,
    measured_at      TIMESTAMP    NOT NULL,
    CONSTRAINT chk_lab_value_present CHECK (value IS NOT NULL OR text_value IS NOT NULL)
);
CREATE INDEX idx_lab_values_patient ON lab_values (patient_id, name, measured_at);
CREATE INDEX idx_lab_values_order ON lab_values (order_id);

-- ============ Qabuldan keyin baholash (NPS) ============
CREATE TABLE nps_responses (
    id             BIGSERIAL PRIMARY KEY,
    appointment_id BIGINT       NOT NULL UNIQUE REFERENCES appointments (id),
    patient_id     BIGINT       NOT NULL REFERENCES users (id),
    doctor_id      BIGINT       NOT NULL REFERENCES doctors (id),
    score          INT     NOT NULL CHECK (score BETWEEN 0 AND 10),
    comment        VARCHAR(1000),
    created_at     TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX idx_nps_created ON nps_responses (created_at);

-- ============ Xizmat bo'yicha ish haqi foizi (bo'sh = shifokorning umumiy foizi) ============
ALTER TABLE services ADD COLUMN commission_percent NUMERIC(5, 2) CHECK (commission_percent BETWEEN 0 AND 100);
