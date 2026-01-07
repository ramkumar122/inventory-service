CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE IF NOT EXISTS inventory_items (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    sku varchar(64) NOT NULL,
    location varchar(64) NOT NULL,
    quantity integer NOT NULL,
    status varchar(32) NOT NULL,
    source varchar(64),
    attributes jsonb,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_quantity_nonneg CHECK (quantity >= 0)
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_inventory_sku_location
    ON inventory_items (sku, location);

CREATE INDEX IF NOT EXISTS idx_inventory_sku
    ON inventory_items (sku);

CREATE INDEX IF NOT EXISTS idx_inventory_location
    ON inventory_items (location);

CREATE INDEX IF NOT EXISTS idx_inventory_status
    ON inventory_items (status);

CREATE INDEX IF NOT EXISTS idx_inventory_updated_at
    ON inventory_items (updated_at);

CREATE INDEX IF NOT EXISTS idx_inventory_quantity
    ON inventory_items (quantity);
