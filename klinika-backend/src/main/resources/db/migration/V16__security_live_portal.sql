-- Stage 9: kirish xavfsizligi (seanslar, ikki bosqichli kirish, parolni tiklash), xodim ruxsatlari,
-- audit jurnalini kengaytirish va bemor kalendari.

-- 1) Foydalanuvchi: ruxsatlar, tokenlarni bekor qilish vaqti, ikki bosqichli kirish, kalendar havolasi
ALTER TABLE users ADD COLUMN permissions        VARCHAR(500);   -- vergul bilan: CASH,CRM...; NULL = rol bo'yicha standart
ALTER TABLE users ADD COLUMN tokens_valid_after TIMESTAMP;      -- bundan oldin berilgan access tokenlar qabul qilinmaydi
ALTER TABLE users ADD COLUMN password_changed_at TIMESTAMP;
ALTER TABLE users ADD COLUMN totp_secret        VARCHAR(200);   -- shifrlangan (AES-GCM)
ALTER TABLE users ADD COLUMN totp_enabled       BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE users ADD COLUMN totp_last_step     BIGINT;         -- bitta kod ikki marta ishlatilmasin
ALTER TABLE users ADD COLUMN recovery_codes     VARCHAR(1000);  -- zaxira kodlar xeshi (SHA-256), vergul bilan
ALTER TABLE users ADD COLUMN calendar_token     VARCHAR(64) UNIQUE;

-- 2) Kirish seanslari: har bir qurilma uchun alohida refresh token (bazada faqat xeshi saqlanadi)
CREATE TABLE user_sessions (
    id            BIGSERIAL PRIMARY KEY,
    user_id       BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash    VARCHAR(64)  NOT NULL UNIQUE,
    previous_hash VARCHAR(64),                    -- oldingi token: qayta ishlatilsa, token o'g'irlangan bo'lishi mumkin
    rotated_at    TIMESTAMP,
    user_agent    VARCHAR(300),
    ip            VARCHAR(64),
    remember      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP    NOT NULL DEFAULT now(),
    last_used_at  TIMESTAMP    NOT NULL DEFAULT now(),
    expires_at    TIMESTAMP    NOT NULL,
    revoked_at    TIMESTAMP
);
CREATE INDEX idx_user_sessions_user ON user_sessions (user_id) WHERE revoked_at IS NULL;
CREATE INDEX idx_user_sessions_previous ON user_sessions (previous_hash) WHERE previous_hash IS NOT NULL;

-- 3) Parolni tiklash havolalari (bir martalik, 30 daqiqa)
CREATE TABLE password_reset_tokens (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMP   NOT NULL,
    used_at    TIMESTAMP,
    created_at TIMESTAMP   NOT NULL DEFAULT now()
);

-- 4) Audit jurnali: IP manzil va qidiruv uchun indekslar
ALTER TABLE audit_log ADD COLUMN ip VARCHAR(64);
ALTER TABLE audit_log ALTER COLUMN action TYPE VARCHAR(60);
CREATE INDEX idx_audit_log_actor ON audit_log (actor_id, id DESC);
CREATE INDEX idx_audit_log_entity ON audit_log (entity_type, entity_id);
