-- Shifokorning ta'til va dam olish kunlari (sana oralig'i, ikkala chegara ham kiradi)
CREATE TABLE doctor_time_off (
    id         BIGSERIAL PRIMARY KEY,
    doctor_id  BIGINT       NOT NULL REFERENCES doctors (id) ON DELETE CASCADE,
    start_date DATE         NOT NULL,
    end_date   DATE         NOT NULL,
    reason     VARCHAR(200),
    created_at TIMESTAMP    NOT NULL DEFAULT now(),
    CONSTRAINT chk_time_off_range CHECK (end_date >= start_date),
    -- Bitta shifokorning ikki ta'til davri ustma-ust tusha olmaydi
    CONSTRAINT no_overlapping_time_off EXCLUDE USING gist (
        doctor_id WITH =,
        daterange(start_date, end_date, '[]') WITH &&
    )
);

CREATE INDEX idx_time_off_doctor ON doctor_time_off (doctor_id, end_date);

-- Shifokorning qabul bo'yicha izohi yoki tashxisi (bemor tarixida ko'rinadi)
ALTER TABLE appointments ADD COLUMN doctor_note TEXT;
