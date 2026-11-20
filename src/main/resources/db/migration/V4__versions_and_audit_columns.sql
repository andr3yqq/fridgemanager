-- Optimistic locking version and automatic audit columns.
ALTER TABLE fridges ADD COLUMN version bigint NOT NULL DEFAULT 0;
ALTER TABLE fridges ADD COLUMN created_at timestamp(6) with time zone NOT NULL DEFAULT now();
ALTER TABLE fridges ADD COLUMN updated_at timestamp(6) with time zone NOT NULL DEFAULT now();
ALTER TABLE fridges ADD COLUMN created_by varchar(255);

ALTER TABLE item_record ADD COLUMN version bigint NOT NULL DEFAULT 0;
ALTER TABLE item_record ADD COLUMN created_at timestamp(6) with time zone NOT NULL DEFAULT now();
ALTER TABLE item_record ADD COLUMN updated_at timestamp(6) with time zone NOT NULL DEFAULT now();
ALTER TABLE item_record ADD COLUMN created_by varchar(255);

ALTER TABLE grocery_item ADD COLUMN version bigint NOT NULL DEFAULT 0;
ALTER TABLE grocery_item ADD COLUMN created_at timestamp(6) with time zone NOT NULL DEFAULT now();
ALTER TABLE grocery_item ADD COLUMN updated_at timestamp(6) with time zone NOT NULL DEFAULT now();
ALTER TABLE grocery_item ADD COLUMN created_by varchar(255);

-- grocery_list.created_at was a zone-less server-local timestamp; treat existing values as UTC.
ALTER TABLE grocery_list ALTER COLUMN created_at TYPE timestamp(6) with time zone USING created_at AT TIME ZONE 'UTC';
UPDATE grocery_list SET created_at = now() WHERE created_at IS NULL;
ALTER TABLE grocery_list ALTER COLUMN created_at SET NOT NULL;
ALTER TABLE grocery_list ADD COLUMN version bigint NOT NULL DEFAULT 0;
ALTER TABLE grocery_list ADD COLUMN updated_at timestamp(6) with time zone NOT NULL DEFAULT now();
ALTER TABLE grocery_list ADD COLUMN created_by varchar(255);
