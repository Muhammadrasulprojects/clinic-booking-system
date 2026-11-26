-- Stage 11: audit jurnali arxivi. Eski yozuvlar (standart: 2 yildan eski) asosiy jadvaldan shu yerga ko'chiriladi:
-- jurnal sahifasi va indekslar tez qoladi, tarix esa o'chib ketmaydi (zaxira nusxaga ham kiradi).
CREATE TABLE audit_log_archive (LIKE audit_log INCLUDING DEFAULTS);
ALTER TABLE audit_log_archive ADD PRIMARY KEY (id);
ALTER TABLE audit_log_archive ADD COLUMN archived_at TIMESTAMP NOT NULL DEFAULT now();
CREATE INDEX idx_audit_archive_created ON audit_log_archive (created_at);
