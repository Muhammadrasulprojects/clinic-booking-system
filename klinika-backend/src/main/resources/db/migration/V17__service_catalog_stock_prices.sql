-- Stage 10: xizmatlar katalogi (xizmat yaratib, shifokorlarni ulash) va ombordagi narxlar.

-- 1) Xizmatlar katalogi. Har bir shifokorning xizmati (services) katalogdagi yozuvga bog'lanadi.
--    Shifokorning o'z narxi qoladi (katta shifokorda qimmatroq bo'lishi mumkin), nom va davomiylik katalogdan.
CREATE TABLE service_catalog (
    id               BIGSERIAL PRIMARY KEY,
    name             VARCHAR(150)   NOT NULL,
    duration_minutes INTEGER        NOT NULL CHECK (duration_minutes BETWEEN 5 AND 480),
    price            NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    active           BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMP      NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_service_catalog_name ON service_catalog (lower(name));

-- Mavjud xizmatlar nomi bo'yicha birlashtiriladi ("EKG" va "ekg " bitta xizmat)
INSERT INTO service_catalog (name, duration_minutes, price, active)
SELECT DISTINCT ON (lower(trim(name))) trim(name), duration_minutes, price, TRUE
FROM services
ORDER BY lower(trim(name)), active DESC, id;

UPDATE service_catalog c
SET active = EXISTS (SELECT 1 FROM services s WHERE lower(trim(s.name)) = lower(c.name) AND s.active);

ALTER TABLE services ADD COLUMN catalog_id BIGINT REFERENCES service_catalog (id);
UPDATE services s SET catalog_id = c.id FROM service_catalog c WHERE lower(trim(s.name)) = lower(c.name);

-- Xizmat qayerdan qo'shilmasin (shifokor sahifasi, demo ma'lumot, test), nomi bo'yicha katalogga o'zi bog'lanadi;
-- katalogda bunday nom bo'lmasa, yaratiladi. Shifokor xizmati nomi o'zgarsa, yangi nomdagi yozuvga o'tadi.
CREATE FUNCTION services_link_catalog() RETURNS trigger AS $$
DECLARE
    cid BIGINT;
BEGIN
    NEW.name := trim(NEW.name);
    SELECT id INTO cid FROM service_catalog WHERE lower(name) = lower(NEW.name);
    IF cid IS NULL THEN
        INSERT INTO service_catalog (name, duration_minutes, price)
        VALUES (NEW.name, NEW.duration_minutes, NEW.price)
        ON CONFLICT ((lower(name))) DO NOTHING;
        SELECT id INTO cid FROM service_catalog WHERE lower(name) = lower(NEW.name);
    END IF;
    NEW.catalog_id := cid;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_services_link_catalog
    BEFORE INSERT OR UPDATE OF name ON services
    FOR EACH ROW EXECUTE FUNCTION services_link_catalog();

ALTER TABLE services ALTER COLUMN catalog_id SET NOT NULL;
CREATE INDEX idx_services_catalog ON services (catalog_id);

-- 2) Ombor narxlari: sotish narxi (1 birlik) va partiyaning kirim narxi (1 birlik)
ALTER TABLE stock_items ADD COLUMN price NUMERIC(12, 2) CHECK (price >= 0);
ALTER TABLE stock_batches ADD COLUMN unit_cost NUMERIC(12, 2) CHECK (unit_cost >= 0);
