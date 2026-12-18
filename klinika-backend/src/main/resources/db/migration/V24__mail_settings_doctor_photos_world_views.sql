-- 16.9: 1) tizim sozlamalari (email/SMTP sozlamasi admin panelidan, .env ni tahrirlamasdan);
--       2) shifokor rasmi saytga yuklanadi (fayl ombordagi kaliti va turi);
--       3) world_real / world_demo ko'rinishlari qayta yaratiladi.
--
-- 3-band sababi: V22 ko'rinishlari "SELECT x.*" bilan yaratilgan. PostgreSQL "*" ni yaratilgan paytdagi ustunlarga
-- aylantirib qo'yadi, shuning uchun V23 da qo'shilgan users.email_verified ko'rinishlarda yo'q edi. Hisobot, maosh,
-- statistika va jurnal tranzaksiyalarida (search_path = world_*) JPA foydalanuvchini o'qisa, "column email_verified
-- does not exist" xatosi chiqardi. Endi ko'rinishlar refresh_world_views() funksiyasi bilan yaratiladi:
-- kelgusida shu jadvallarga ustun qo'shgan har bir migratsiya oxirida "SELECT refresh_world_views();" ni chaqiradi.

CREATE TABLE app_settings (
    key         VARCHAR(100) PRIMARY KEY,
    value       TEXT         NOT NULL,
    updated_at  TIMESTAMP    NOT NULL DEFAULT now(),
    updated_by  BIGINT       REFERENCES users (id) ON DELETE SET NULL
);

ALTER TABLE doctors ADD COLUMN photo_key  VARCHAR(300);
ALTER TABLE doctors ADD COLUMN photo_type VARCHAR(50);

CREATE OR REPLACE FUNCTION refresh_world_views() RETURNS void
    LANGUAGE plpgsql AS
$$
DECLARE
    w    text;
    flag text;
    v    record;
BEGIN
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
        EXECUTE format('CREATE VIEW world_%s.audit_log AS SELECT l.* FROM public.audit_log l LEFT JOIN public.users u ON u.id = l.actor_id WHERE %s',
                       w, CASE w WHEN 'demo' THEN 'COALESCE(u.demo, FALSE)' ELSE 'NOT COALESCE(u.demo, FALSE)' END);
    END LOOP;
END
$$;

SELECT refresh_world_views();
