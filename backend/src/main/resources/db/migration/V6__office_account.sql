-- Office Account: what the office really paid each winner, and other money in and out of the office cash.
-- New tables only; nothing existing is changed.

CREATE TABLE winner_payouts (
  id               BIGINT        NOT NULL AUTO_INCREMENT,
  winner_id        BIGINT        NOT NULL,
  amount_paid      DECIMAL(14,2) NOT NULL,
  paid_on          DATE          NOT NULL,
  paid_by_admin_id BIGINT        NULL,
  notes            VARCHAR(255)  NULL,
  created_at       DATETIME(6)   NOT NULL,
  updated_at       DATETIME(6)   NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uq_winner_payouts_winner UNIQUE (winner_id),
  CONSTRAINT fk_winner_payouts_winner FOREIGN KEY (winner_id) REFERENCES winners (id) ON DELETE CASCADE,
  CONSTRAINT fk_winner_payouts_admin FOREIGN KEY (paid_by_admin_id) REFERENCES admins (id) ON DELETE SET NULL,
  CONSTRAINT ck_winner_payouts_amount CHECK (amount_paid >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE office_entries (
  id                   BIGINT        NOT NULL AUTO_INCREMENT,
  entry_type           VARCHAR(12)   NOT NULL,
  amount               DECIMAL(14,2) NOT NULL,
  entry_date           DATE          NOT NULL,
  handled_by_admin_id  BIGINT        NULL,
  notes                VARCHAR(255)  NOT NULL,
  created_at           DATETIME(6)   NOT NULL,
  updated_at           DATETIME(6)   NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_office_entries_admin FOREIGN KEY (handled_by_admin_id) REFERENCES admins (id) ON DELETE SET NULL,
  CONSTRAINT ck_office_entries_type CHECK (entry_type IN ('DEPOSIT', 'WITHDRAWAL', 'EXPENSE')),
  CONSTRAINT ck_office_entries_amount CHECK (amount > 0),
  INDEX ix_office_entries_date (entry_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
