-- 16.3: haqiqiy va demo dunyo uchun ko'rinishlar (view).
-- Hisobot, statistika, maosh va jurnal so'rovlari jadval nomlarini sxemasiz yozadi (appointments, invoices ...).
-- Hisobot tranzaksiyasi boshida "SET LOCAL search_path = world_real, public" (yoki world_demo) bajariladi:
-- shunda o'sha so'rovlarning o'zi faqat bitta dunyo ma'lumotini ko'radi (WorldScope).
-- Dunyo bemor (users.demo) bo'yicha aniqlanadi; demo bemor faqat demo shifokorga yoziladi.
--
-- DIQQAT (kelgusi migratsiyalar uchun): bu jadvallarning ustunini o'chirish yoki turini o'zgartirishdan oldin
-- ko'rinishlarni DROP qilib, keyin shu fayldagidek qayta yarating.

DO $$
DECLARE
    w    text;
    flag text;
BEGIN
    FOREACH w IN ARRAY ARRAY['real', 'demo'] LOOP
        flag := CASE w WHEN 'demo' THEN 'u.demo' ELSE 'NOT u.demo' END;
        EXECUTE format('CREATE SCHEMA IF NOT EXISTS world_%s', w);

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
END $$;
