-- Rules that were only enforced in Java (or not at all) now also live in the database.

ALTER TABLE fridges ALTER COLUMN name TYPE varchar(100);
ALTER TABLE fridges ALTER COLUMN name SET NOT NULL;
ALTER TABLE fridges ALTER COLUMN owner_id SET NOT NULL;

ALTER TABLE item_record ALTER COLUMN name TYPE varchar(100);
ALTER TABLE item_record ALTER COLUMN name SET NOT NULL;
ALTER TABLE item_record ALTER COLUMN description TYPE varchar(500);
ALTER TABLE item_record ALTER COLUMN category TYPE varchar(50);
ALTER TABLE item_record ALTER COLUMN quantity SET NOT NULL;
ALTER TABLE item_record ALTER COLUMN fridge_id SET NOT NULL;
-- Money is exact decimal, not binary floating point.
ALTER TABLE item_record ALTER COLUMN price TYPE numeric(10, 2);
-- An item that is used up is removed, so a stored quantity is always positive.
ALTER TABLE item_record ADD CONSTRAINT item_record_quantity_positive CHECK (quantity > 0);
ALTER TABLE item_record ADD CONSTRAINT item_record_price_not_negative CHECK (price IS NULL OR price >= 0);
ALTER TABLE item_record ADD CONSTRAINT item_record_expiry_not_before_purchase
    CHECK (expiration_date IS NULL OR buying_date IS NULL OR expiration_date >= buying_date);

ALTER TABLE grocery_list ALTER COLUMN name TYPE varchar(100);
ALTER TABLE grocery_list ALTER COLUMN name SET NOT NULL;
ALTER TABLE grocery_list ALTER COLUMN description TYPE varchar(500);
ALTER TABLE grocery_list ALTER COLUMN fridge_id SET NOT NULL;
ALTER TABLE grocery_list ALTER COLUMN user_id SET NOT NULL;

ALTER TABLE grocery_item ALTER COLUMN name TYPE varchar(100);
ALTER TABLE grocery_item ALTER COLUMN name SET NOT NULL;
ALTER TABLE grocery_item ALTER COLUMN description TYPE varchar(500);
ALTER TABLE grocery_item ALTER COLUMN category TYPE varchar(50);
ALTER TABLE grocery_item ALTER COLUMN quantity SET NOT NULL;
ALTER TABLE grocery_item ALTER COLUMN grocery_list_id SET NOT NULL;
ALTER TABLE grocery_item ADD CONSTRAINT grocery_item_quantity_positive CHECK (quantity > 0);

ALTER TABLE fridge_user_log ALTER COLUMN action SET NOT NULL;
ALTER TABLE fridge_user_log ALTER COLUMN "timestamp" SET NOT NULL;

-- PostgreSQL does not index foreign keys on its own; these back the per-household queries.
CREATE INDEX idx_app_user_fridge ON app_user (fridge_id);
CREATE INDEX idx_fridges_owner ON fridges (owner_id);
CREATE INDEX idx_item_record_fridge_expiration ON item_record (fridge_id, expiration_date);
CREATE INDEX idx_item_record_fridge_category ON item_record (fridge_id, category);
CREATE INDEX idx_grocery_list_fridge ON grocery_list (fridge_id);
CREATE INDEX idx_grocery_list_user ON grocery_list (user_id);
CREATE INDEX idx_grocery_item_list ON grocery_item (grocery_list_id);
CREATE INDEX idx_fridge_user_log_fridge_time ON fridge_user_log (fridge_id, "timestamp" DESC);
CREATE INDEX idx_fridge_user_log_user ON fridge_user_log (user_id);
