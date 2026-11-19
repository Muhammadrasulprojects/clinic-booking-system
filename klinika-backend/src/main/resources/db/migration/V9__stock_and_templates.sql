-- ============ Ombor: dori va sarf materiallari ============
CREATE TABLE stock_items (
    id           BIGSERIAL PRIMARY KEY,
    name         VARCHAR(150)   NOT NULL,
    kind         VARCHAR(10)    NOT NULL CHECK (kind IN ('DRUG', 'SUPPLY')),
    unit         VARCHAR(20)    NOT NULL,                       -- dona, ml, quti...
    min_quantity NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (min_quantity >= 0),
    active       BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMP      NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX uq_stock_items_name ON stock_items (lower(name));

-- Partiya: bir kirimdagi bir xil muddatli tovar. Muddati bo'yicha (FEFO) sarflanadi.
CREATE TABLE stock_batches (
    id            BIGSERIAL PRIMARY KEY,
    item_id       BIGINT         NOT NULL REFERENCES stock_items (id),
    batch_no      VARCHAR(60),
    expires_on    DATE,
    quantity_in   NUMERIC(12, 2) NOT NULL CHECK (quantity_in > 0),
    quantity_left NUMERIC(12, 2) NOT NULL CHECK (quantity_left >= 0),
    supplier      VARCHAR(150),
    received_at   TIMESTAMP      NOT NULL DEFAULT now(),
    received_by   BIGINT         NOT NULL REFERENCES users (id)
);

CREATE INDEX idx_stock_batches_item ON stock_batches (item_id, expires_on) WHERE quantity_left > 0;

-- Har bir o'zgarish yoziladi (ishonchli tarix). quantity: kirimda +, chiqimda -.
CREATE TABLE stock_movements (
    id              BIGSERIAL PRIMARY KEY,
    item_id         BIGINT         NOT NULL REFERENCES stock_items (id),
    batch_id        BIGINT         REFERENCES stock_batches (id),
    type            VARCHAR(10)    NOT NULL CHECK (type IN ('RECEIPT', 'DISPENSE', 'WRITE_OFF', 'ADJUST')),
    quantity        NUMERIC(12, 2) NOT NULL CHECK (quantity <> 0),
    reason          VARCHAR(200),
    appointment_id  BIGINT         REFERENCES appointments (id),
    created_by      BIGINT         NOT NULL REFERENCES users (id),
    created_by_name VARCHAR(150)   NOT NULL,
    created_at      TIMESTAMP      NOT NULL DEFAULT now()
);

CREATE INDEX idx_stock_movements_item ON stock_movements (item_id, created_at DESC);
CREATE INDEX idx_stock_movements_created ON stock_movements (created_at DESC);

-- ============ Shifokor shablonlari ============
CREATE TABLE record_templates (
    id              BIGSERIAL PRIMARY KEY,
    doctor_id       BIGINT       NOT NULL REFERENCES doctors (id),
    name            VARCHAR(100) NOT NULL,
    complaints      VARCHAR(2000),
    diagnosis       VARCHAR(2000),
    icd10_code      VARCHAR(10),
    recommendations VARCHAR(4000),
    items_json      TEXT         NOT NULL DEFAULT '[]',
    created_at      TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at      TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX uq_record_templates_name ON record_templates (doctor_id, lower(name));
