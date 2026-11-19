-- ============ Yangi rol: laborant ============
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check;
ALTER TABLE users ADD CONSTRAINT users_role_check
    CHECK (role IN ('PATIENT', 'DOCTOR', 'ADMIN', 'RECEPTIONIST', 'LABORANT'));

-- ============ Shifokor ish haqi: tushumdan foiz ============
ALTER TABLE doctors ADD COLUMN commission_percent NUMERIC(5, 2) NOT NULL DEFAULT 0
    CHECK (commission_percent BETWEEN 0 AND 100);

-- ============ Kassa: hisob-faktura va to'lovlar ============
CREATE TABLE invoices (
    id             BIGSERIAL PRIMARY KEY,
    appointment_id BIGINT         NOT NULL UNIQUE REFERENCES appointments (id),
    patient_id     BIGINT         NOT NULL REFERENCES users (id),
    doctor_id      BIGINT         NOT NULL REFERENCES doctors (id),
    description    VARCHAR(200)   NOT NULL,
    amount         NUMERIC(12, 2) NOT NULL CHECK (amount >= 0),
    discount       NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (discount >= 0),
    paid           NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (paid >= 0),
    status         VARCHAR(12)    NOT NULL CHECK (status IN ('UNPAID', 'PARTIAL', 'PAID', 'CANCELLED')),
    created_by     BIGINT         NOT NULL REFERENCES users (id),
    created_at     TIMESTAMP      NOT NULL DEFAULT now(),
    CONSTRAINT chk_invoice_discount CHECK (discount <= amount),
    CONSTRAINT chk_invoice_paid CHECK (paid <= amount - discount)
);

CREATE INDEX idx_invoices_patient ON invoices (patient_id);
CREATE INDEX idx_invoices_doctor ON invoices (doctor_id);
CREATE INDEX idx_invoices_status ON invoices (status);

CREATE TABLE payments (
    id                 BIGSERIAL PRIMARY KEY,
    invoice_id         BIGINT         NOT NULL REFERENCES invoices (id),
    amount             NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    method             VARCHAR(10)    NOT NULL CHECK (method IN ('CASH', 'CARD', 'TRANSFER')),
    paid_at            TIMESTAMP      NOT NULL DEFAULT now(),
    received_by        BIGINT         NOT NULL REFERENCES users (id),
    received_by_name   VARCHAR(150)   NOT NULL
);

CREATE INDEX idx_payments_invoice ON payments (invoice_id);
CREATE INDEX idx_payments_paid_at ON payments (paid_at);

-- ============ Tahlil buyurtmalari va yo'llanmalar ============
CREATE TABLE clinical_orders (
    id                  BIGSERIAL PRIMARY KEY,
    kind                VARCHAR(10)  NOT NULL CHECK (kind IN ('LAB', 'REFERRAL')),
    appointment_id      BIGINT       NOT NULL REFERENCES appointments (id),
    patient_id          BIGINT       NOT NULL REFERENCES users (id),
    family_member_id    BIGINT       REFERENCES family_members (id),
    doctor_id           BIGINT       NOT NULL REFERENCES doctors (id),
    title               VARCHAR(200) NOT NULL,           -- tahlillar ro'yxati yoki yo'llanma sababi
    note                VARCHAR(1000),
    target_specialty_id BIGINT       REFERENCES specialties (id),   -- faqat yo'llanma uchun
    status              VARCHAR(12)  NOT NULL CHECK (status IN ('ORDERED', 'IN_PROGRESS', 'DONE', 'CANCELLED')),
    created_at          TIMESTAMP    NOT NULL DEFAULT now(),
    done_at             TIMESTAMP,
    handled_by          BIGINT       REFERENCES users (id)
);

CREATE INDEX idx_orders_status ON clinical_orders (kind, status);
CREATE INDEX idx_orders_patient ON clinical_orders (patient_id);
CREATE INDEX idx_orders_appointment ON clinical_orders (appointment_id);

-- Natija qaysi buyurtma uchun yuklangani (qo'lda yuklanganlarda NULL)
ALTER TABLE lab_results ADD COLUMN order_id BIGINT REFERENCES clinical_orders (id);

-- ============ Qayta qabul ============
CREATE TABLE follow_ups (
    id               BIGSERIAL PRIMARY KEY,
    appointment_id   BIGINT       NOT NULL UNIQUE REFERENCES appointments (id),
    patient_id       BIGINT       NOT NULL REFERENCES users (id),
    family_member_id BIGINT       REFERENCES family_members (id),
    doctor_id        BIGINT       NOT NULL REFERENCES doctors (id),
    due_date         DATE         NOT NULL,
    note             VARCHAR(300),
    reminded_at      TIMESTAMP,
    created_at       TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX idx_follow_ups_due ON follow_ups (due_date) WHERE reminded_at IS NULL;
CREATE INDEX idx_follow_ups_patient ON follow_ups (patient_id);
