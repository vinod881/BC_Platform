-- BC Management System: initial schema. All timestamps are stored in UTC.

CREATE TABLE admins (
  id                   BIGINT       NOT NULL AUTO_INCREMENT,
  username             VARCHAR(40)  NOT NULL,
  password_hash        VARCHAR(100) NOT NULL,
  full_name            VARCHAR(80)  NOT NULL,
  role                 VARCHAR(20)  NOT NULL,
  enabled              BOOLEAN      NOT NULL DEFAULT TRUE,
  must_change_password BOOLEAN      NOT NULL DEFAULT TRUE,
  failed_attempts      INT          NOT NULL DEFAULT 0,
  locked_until         DATETIME(6)  NULL,
  last_login_at        DATETIME(6)  NULL,
  created_at           DATETIME(6)  NOT NULL,
  updated_at           DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uq_admins_username UNIQUE (username),
  CONSTRAINT ck_admins_role CHECK (role IN ('SUPER_ADMIN', 'ADMIN'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE refresh_tokens (
  id         BIGINT      NOT NULL AUTO_INCREMENT,
  admin_id   BIGINT      NOT NULL,
  token_hash VARCHAR(64) NOT NULL,
  expires_at DATETIME(6) NOT NULL,
  revoked_at DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uq_refresh_token_hash UNIQUE (token_hash),
  CONSTRAINT fk_refresh_admin FOREIGN KEY (admin_id) REFERENCES admins (id) ON DELETE CASCADE,
  INDEX ix_refresh_admin (admin_id),
  INDEX ix_refresh_expires (expires_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE bc_groups (
  id              BIGINT        NOT NULL AUTO_INCREMENT,
  name            VARCHAR(80)   NOT NULL,
  monthly_amount  DECIMAL(12,2) NOT NULL,
  seats           INT           NOT NULL,
  duration_months INT           NOT NULL,
  start_month     DATE          NOT NULL,
  bc_day          INT           NOT NULL,
  due_day         INT           NOT NULL,
  status          VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE',
  notes           VARCHAR(500)  NULL,
  closed_at       DATETIME(6)   NULL,
  version         BIGINT        NOT NULL DEFAULT 0,
  created_at      DATETIME(6)   NOT NULL,
  updated_at      DATETIME(6)   NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uq_bc_groups_name UNIQUE (name),
  CONSTRAINT ck_bc_groups_amount CHECK (monthly_amount > 0),
  CONSTRAINT ck_bc_groups_seats CHECK (seats BETWEEN 1 AND 200),
  CONSTRAINT ck_bc_groups_duration CHECK (duration_months BETWEEN 1 AND 120),
  CONSTRAINT ck_bc_groups_days CHECK (bc_day BETWEEN 1 AND 28 AND due_day BETWEEN 1 AND 28 AND due_day >= bc_day),
  CONSTRAINT ck_bc_groups_status CHECK (status IN ('ACTIVE', 'CLOSED', 'ARCHIVED')),
  INDEX ix_bc_groups_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE members (
  id             BIGINT        NOT NULL AUTO_INCREMENT,
  group_id       BIGINT        NOT NULL,
  seat_no        INT           NOT NULL,
  name           VARCHAR(80)   NOT NULL,
  phone          VARCHAR(10)   NULL,
  details        VARCHAR(255)  NULL,
  monthly_amount DECIMAL(12,2) NOT NULL,
  joining_date   DATE          NOT NULL,
  status         VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE',
  version        BIGINT        NOT NULL DEFAULT 0,
  created_at     DATETIME(6)   NOT NULL,
  updated_at     DATETIME(6)   NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_members_group FOREIGN KEY (group_id) REFERENCES bc_groups (id),
  CONSTRAINT uq_members_seat UNIQUE (group_id, seat_no),
  CONSTRAINT ck_members_seat CHECK (seat_no >= 1),
  CONSTRAINT ck_members_amount CHECK (monthly_amount > 0),
  CONSTRAINT ck_members_phone CHECK (phone IS NULL OR phone REGEXP '^[0-9]{10}$'),
  CONSTRAINT ck_members_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
  INDEX ix_members_name (name),
  INDEX ix_members_phone (phone)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE monthly_collections (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  group_id    BIGINT      NOT NULL,
  month_start DATE        NOT NULL,
  bc_date     DATE        NOT NULL,
  due_date    DATE        NOT NULL,
  status      VARCHAR(10) NOT NULL DEFAULT 'OPEN',
  locked_at   DATETIME(6) NULL,
  manually_unlocked BOOLEAN NOT NULL DEFAULT FALSE,
  created_at  DATETIME(6) NOT NULL,
  updated_at  DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_collections_group FOREIGN KEY (group_id) REFERENCES bc_groups (id),
  CONSTRAINT uq_collections_group_month UNIQUE (group_id, month_start),
  CONSTRAINT ck_collections_dates CHECK (due_date >= bc_date),
  CONSTRAINT ck_collections_status CHECK (status IN ('OPEN', 'LOCKED')),
  INDEX ix_collections_month (month_start),
  INDEX ix_collections_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE payments (
  id               BIGINT        NOT NULL AUTO_INCREMENT,
  collection_id    BIGINT        NOT NULL,
  member_id        BIGINT        NOT NULL,
  amount_due       DECIMAL(12,2) NOT NULL,
  amount_paid      DECIMAL(12,2) NOT NULL DEFAULT 0,
  status           VARCHAR(10)   NOT NULL DEFAULT 'PENDING',
  paid_date        DATE          NULL,
  paid_to_admin_id BIGINT        NULL,
  receipt_no       VARCHAR(30)   NULL,
  notes            VARCHAR(255)  NULL,
  version          BIGINT        NOT NULL DEFAULT 0,
  created_at       DATETIME(6)   NOT NULL,
  updated_at       DATETIME(6)   NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_payments_collection FOREIGN KEY (collection_id) REFERENCES monthly_collections (id),
  CONSTRAINT fk_payments_member FOREIGN KEY (member_id) REFERENCES members (id),
  CONSTRAINT fk_payments_admin FOREIGN KEY (paid_to_admin_id) REFERENCES admins (id) ON DELETE SET NULL,
  CONSTRAINT uq_payments_collection_member UNIQUE (collection_id, member_id),
  CONSTRAINT uq_payments_receipt UNIQUE (receipt_no),
  CONSTRAINT ck_payments_amounts CHECK (amount_due > 0 AND amount_paid >= 0),
  CONSTRAINT ck_payments_state CHECK (
    (status = 'PAID' AND paid_date IS NOT NULL AND amount_paid = amount_due)
    OR (status = 'PENDING' AND amount_paid = 0)),
  INDEX ix_payments_member (member_id),
  INDEX ix_payments_status (status),
  INDEX ix_payments_paid_date (paid_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE winners (
  id                   BIGINT        NOT NULL AUTO_INCREMENT,
  group_id             BIGINT        NOT NULL,
  collection_id        BIGINT        NOT NULL,
  member_id            BIGINT        NOT NULL,
  selected_by_admin_id BIGINT        NULL,
  payout_amount        DECIMAL(14,2) NOT NULL,
  notes                VARCHAR(255)  NULL,
  created_at           DATETIME(6)   NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_winners_group FOREIGN KEY (group_id) REFERENCES bc_groups (id),
  CONSTRAINT fk_winners_collection FOREIGN KEY (collection_id) REFERENCES monthly_collections (id),
  CONSTRAINT fk_winners_member FOREIGN KEY (member_id) REFERENCES members (id),
  CONSTRAINT fk_winners_admin FOREIGN KEY (selected_by_admin_id) REFERENCES admins (id) ON DELETE SET NULL,
  CONSTRAINT uq_winners_collection UNIQUE (collection_id),
  CONSTRAINT uq_winners_group_member UNIQUE (group_id, member_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE notifications (
  id                BIGINT        NOT NULL AUTO_INCREMENT,
  kind              VARCHAR(20)   NOT NULL,
  group_id          BIGINT        NOT NULL,
  collection_id     BIGINT        NOT NULL,
  member_id         BIGINT        NOT NULL,
  notification_date DATE          NOT NULL,
  message           VARCHAR(1000) NOT NULL,
  status            VARCHAR(10)   NOT NULL DEFAULT 'PENDING',
  handled_at        DATETIME(6)   NULL,
  handled_by        VARCHAR(40)   NULL,
  created_at        DATETIME(6)   NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_notifications_group FOREIGN KEY (group_id) REFERENCES bc_groups (id) ON DELETE CASCADE,
  CONSTRAINT fk_notifications_collection FOREIGN KEY (collection_id) REFERENCES monthly_collections (id) ON DELETE CASCADE,
  CONSTRAINT fk_notifications_member FOREIGN KEY (member_id) REFERENCES members (id) ON DELETE CASCADE,
  CONSTRAINT uq_notifications_dedupe UNIQUE (collection_id, member_id, kind, notification_date),
  CONSTRAINT ck_notifications_kind CHECK (kind IN ('BEFORE_BC', 'ON_BC', 'AFTER_BC', 'OVERDUE')),
  CONSTRAINT ck_notifications_status CHECK (status IN ('PENDING', 'SENT', 'DISMISSED')),
  INDEX ix_notifications_status_date (status, notification_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE audit_logs (
  id             BIGINT        NOT NULL AUTO_INCREMENT,
  admin_username VARCHAR(40)   NOT NULL,
  action         VARCHAR(60)   NOT NULL,
  entity_type    VARCHAR(40)   NOT NULL,
  entity_id      VARCHAR(40)   NULL,
  details        VARCHAR(2000) NULL,
  ip_address     VARCHAR(45)   NULL,
  created_at     DATETIME(6)   NOT NULL,
  PRIMARY KEY (id),
  INDEX ix_audit_created (created_at),
  INDEX ix_audit_admin (admin_username),
  INDEX ix_audit_entity (entity_type, entity_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE settings (
  setting_key   VARCHAR(60)  NOT NULL,
  setting_value VARCHAR(500) NOT NULL,
  updated_at    DATETIME(6)  NOT NULL,
  PRIMARY KEY (setting_key)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
