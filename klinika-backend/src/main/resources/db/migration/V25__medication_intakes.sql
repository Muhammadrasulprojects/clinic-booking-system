-- 16.10: bemor dori ichganini belgilaydi ("Ichdim"). Bitta jadval, bitta kun, bitta vaqt — bitta yozuv.
-- Retsept qayta saqlanib jadval qayta qurilsa, eski belgilar ham o'chadi (ON DELETE CASCADE).
CREATE TABLE medication_intakes (
    id          BIGSERIAL PRIMARY KEY,
    plan_id     BIGINT      NOT NULL REFERENCES medication_plans (id) ON DELETE CASCADE,
    intake_date DATE        NOT NULL,
    slot        VARCHAR(5)  NOT NULL,
    taken_at    TIMESTAMP   NOT NULL,
    CONSTRAINT uq_medication_intake UNIQUE (plan_id, intake_date, slot)
);

CREATE INDEX idx_medication_intakes_plan ON medication_intakes (plan_id, intake_date);
