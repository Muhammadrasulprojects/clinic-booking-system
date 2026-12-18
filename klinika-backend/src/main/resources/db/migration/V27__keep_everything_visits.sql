-- 16.12
-- 1) Hech narsa yo'qolmasin: shifokor "o'chirgan" tahlil fayli endi faqat yashiriladi (kim va qachon), fayl o'zi
--    saqlanadi; admin "Tizim" sahifasida ko'radi va qaytaradi.
-- 2) Sayt tashriflari statistikasi: anonim (brauzerdagi tasodifiy identifikatorning xeshi, IP saqlanmaydi),
--    kun / sahifa / qurilma bo'yicha. Bitta kishi bitta sahifani kun davomida qayta ochsa — bitta qator, views oshadi.
-- 3) Jurnal ko'rinishi arxivni ham o'z ichiga oladi: "Jurnal" sahifasida butun tarix, arxivlash faqat tezlik uchun.

ALTER TABLE lab_results ADD COLUMN deleted_at TIMESTAMP;
ALTER TABLE lab_results ADD COLUMN deleted_by BIGINT REFERENCES users (id) ON DELETE SET NULL;
CREATE INDEX idx_lab_results_deleted ON lab_results (deleted_at) WHERE deleted_at IS NOT NULL;

CREATE TABLE site_visits (
    day       DATE         NOT NULL,
    visitor   VARCHAR(64)  NOT NULL,
    path      VARCHAR(80)  NOT NULL,
    device    VARCHAR(10)  NOT NULL,
    role      VARCHAR(20)  NOT NULL DEFAULT 'GUEST',
    referrer  VARCHAR(80),
    views     INT          NOT NULL DEFAULT 1,
    first_at  TIMESTAMP    NOT NULL DEFAULT now(),
    last_at   TIMESTAMP    NOT NULL DEFAULT now(),
    PRIMARY KEY (day, visitor, path)
);
CREATE INDEX idx_site_visits_last ON site_visits (last_at);
CREATE INDEX idx_site_visits_visitor ON site_visits (visitor, day);

CREATE OR REPLACE FUNCTION refresh_world_views() RETURNS void
    LANGUAGE plpgsql AS
$$
DECLARE
    w    text;
    flag text;
    v    record;
    cols  text;
    aflag text;
BEGIN
    -- audit_log ustunlari (arxivda qo'shimcha archived_at bor): UNION ikkala tomonda bir xil ro'yxat
    SELECT string_agg('l.' || quote_ident(column_name), ', ' ORDER BY ordinal_position) INTO cols
      FROM information_schema.columns WHERE table_schema = 'public' AND table_name = 'audit_log';
    FOREACH w IN ARRAY ARRAY['real', 'demo'] LOOP
        flag := CASE w WHEN 'demo' THEN 'u.demo' ELSE 'NOT u.demo' END;
        EXECUTE format('CREATE SCHEMA IF NOT EXISTS world_%s', w);
        FOR v IN SELECT table_name FROM information_schema.views WHERE table_schema = 'world_' || w LOOP
            EXECUTE format('DROP VIEW world_%s.%I', w, v.table_name);
        END LOOP;

        EXECUTE format('CREATE VIEW world_%s.users AS SELECT u.* FROM public.users u WHERE %s', w, flag);
        EXECUTE format('CREATE VIEW world_%s.doctors AS SELECT d.* FROM public.doctors d JOIN public.users u ON u.id = d.user_id WHERE %s', w, flag);
        EXECUTE format('CREATE VIEW world_%s.appointments AS SELECT a.* FROM public.appointments a JOIN public.users u ON u.id = a.patient_id WHERE %s', w, flag);
        EXECUTE format('CREATE VIEW world_%s.invoices AS SELECT i.* FROM public.invoices i JOIN public.users u ON u.id = i.patient_id WHERE %s', w, flag);
        EXECUTE format('CREATE VIEW world_%s.payments AS SELECT p.* FROM public.payments p JOIN public.invoices i ON i.id = p.invoice_id JOIN public.users u ON u.id = i.patient_id WHERE %s', w, flag);
        EXECUTE format('CREATE VIEW world_%s.reviews AS SELECT r.* FROM public.reviews r JOIN public.users u ON u.id = r.patient_id WHERE %s', w, flag);
        EXECUTE format('CREATE VIEW world_%s.nps_responses AS SELECT n.* FROM public.nps_responses n JOIN public.users u ON u.id = n.patient_id WHERE %s', w, flag);
        EXECUTE format('CREATE VIEW world_%s.promo_redemptions AS SELECT r.* FROM public.promo_redemptions r JOIN public.users u ON u.id = r.patient_id WHERE %s', w, flag);
        EXECUTE format('CREATE VIEW world_%s.crm_contacts AS SELECT c.* FROM public.crm_contacts c JOIN public.users u ON u.id = c.patient_id WHERE %s', w, flag);
        EXECUTE format('CREATE VIEW world_%s.family_members AS SELECT f.* FROM public.family_members f JOIN public.users u ON u.id = f.owner_id WHERE %s', w, flag);
        EXECUTE format('CREATE VIEW world_%s.cash_shifts AS SELECT s.* FROM public.cash_shifts s JOIN public.users u ON u.id = s.cashier_id WHERE %s', w, flag);
        -- Jurnal: kim qilgani bo'yicha. Kirmagan foydalanuvchi va tizim yozuvlari haqiqiy dunyoda.
        -- 16.12: arxivdagi (eski) yozuvlar ham shu yerda — "Jurnal" sahifasi va eksport butun tarixni ko'radi.
        aflag := CASE w WHEN 'demo' THEN 'COALESCE(u.demo, FALSE)' ELSE 'NOT COALESCE(u.demo, FALSE)' END;
        EXECUTE format('CREATE VIEW world_%s.audit_log AS '
                       'SELECT %s FROM public.audit_log l LEFT JOIN public.users u ON u.id = l.actor_id WHERE %s '
                       'UNION ALL '
                       'SELECT %s FROM public.audit_log_archive l LEFT JOIN public.users u ON u.id = l.actor_id WHERE %s',
                       w, cols, aflag, cols, aflag);
    END LOOP;
END
$$;

SELECT refresh_world_views();
