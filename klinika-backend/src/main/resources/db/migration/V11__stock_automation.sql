-- Retsept bandini ombor mahsulotiga bog'lash: berish avtomatik hisoblanadi
ALTER TABLE prescription_items
    ADD COLUMN stock_item_id BIGINT REFERENCES stock_items (id),
    ADD COLUMN quantity NUMERIC(10, 2) CHECK (quantity IS NULL OR quantity > 0);

CREATE INDEX idx_prescription_items_stock ON prescription_items (stock_item_id) WHERE stock_item_id IS NOT NULL;

-- Tizim (avtomatik) harakatlari uchun xodim bo'lmasligi mumkin
ALTER TABLE stock_movements ALTER COLUMN created_by DROP NOT NULL;
