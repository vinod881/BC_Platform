-- One Excel file per completed month. The file itself lives in the exports folder; this table remembers where.
CREATE TABLE month_exports (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  collection_id BIGINT       NOT NULL,
  file_name     VARCHAR(200) NOT NULL,
  file_path     VARCHAR(400) NOT NULL,
  size_bytes    BIGINT       NOT NULL,
  generated_at  DATETIME(6)  NOT NULL,
  created_at    DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_month_exports_collection FOREIGN KEY (collection_id) REFERENCES monthly_collections (id) ON DELETE CASCADE,
  CONSTRAINT uq_month_exports_collection UNIQUE (collection_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Speeds up the "paid to Ajay / Akash" totals on the dashboard.
CREATE INDEX idx_payments_paid_to_status ON payments (paid_to_admin_id, status);
