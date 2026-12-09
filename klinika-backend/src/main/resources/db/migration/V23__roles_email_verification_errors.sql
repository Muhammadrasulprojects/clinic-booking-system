-- 16.6: kassir va omborchi rollari, emailni tasdiqlash, xatolar jurnali.

-- 1) Yangi rollar
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check;
ALTER TABLE users ADD CONSTRAINT users_role_check
    CHECK (role IN ('PATIENT', 'DOCTOR', 'ADMIN', 'RECEPTIONIST', 'LABORANT', 'CASHIER', 'WAREHOUSE'));

-- 2) Email tasdiqlangan-mi. Mavjud akkauntlar tasdiqlangan hisoblanadi (ular allaqachon ishlab turibdi);
--    saytda o'zi ro'yxatdan o'tgan yangi bemor emailiga kelgan kodni kiritmaguncha kira olmaydi.
ALTER TABLE users ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT TRUE;

CREATE TABLE email_verifications (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    code_hash   VARCHAR(64) NOT NULL,              -- 6 xonali kodning SHA-256 si (kodning o'zi saqlanmaydi)
    attempts    INT         NOT NULL DEFAULT 0,    -- noto'g'ri urinishlar; 5 tadan keyin kod yaroqsiz
    created_at  TIMESTAMP   NOT NULL,
    expires_at  TIMESTAMP   NOT NULL,
    used_at     TIMESTAMP
);
CREATE INDEX idx_email_verifications_user ON email_verifications (user_id, created_at DESC);

-- 3) Xatolar jurnali: brauzerda sahifa buzilsa yoki serverda kutilmagan xato bo'lsa, admin "Tizim" sahifasida ko'radi.
--    Bir xil xato qayta-qayta yozilmaydi: fingerprint bo'yicha hisoblagich oshadi.
CREATE TABLE error_events (
    id           BIGSERIAL PRIMARY KEY,
    source       VARCHAR(10)   NOT NULL CHECK (source IN ('CLIENT', 'SERVER')),
    fingerprint  VARCHAR(64)   NOT NULL,
    message      VARCHAR(500)  NOT NULL,
    detail       TEXT,                              -- stack (qisqartirilgan)
    path         VARCHAR(300),
    user_id      BIGINT REFERENCES users (id) ON DELETE SET NULL,
    user_agent   VARCHAR(300),
    app_version  VARCHAR(20),
    occurrences  INT           NOT NULL DEFAULT 1,
    first_seen   TIMESTAMP     NOT NULL,
    last_seen    TIMESTAMP     NOT NULL,
    resolved     BOOLEAN       NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX uq_error_events_open ON error_events (fingerprint) WHERE NOT resolved;
CREATE INDEX idx_error_events_last ON error_events (last_seen DESC);
