-- Automatic notifications: contact details, fines, outbox, templates, campaigns and job bookkeeping.

-- TiDB variant: one change per ALTER (TiDB cannot reference a column added in the same statement).
ALTER TABLE members ADD COLUMN email VARCHAR(160) NULL AFTER phone;
ALTER TABLE members ADD COLUMN language VARCHAR(5) NULL AFTER email;

-- amount_due always holds the full amount to pay (base amount + fine), so every total, report and
-- Excel file picks up a fine automatically. fine_amount records how much of it is the fine.
ALTER TABLE payments ADD COLUMN fine_amount DECIMAL(12,2) NOT NULL DEFAULT 0 AFTER amount_paid;
ALTER TABLE payments ADD COLUMN fine_applied_at DATETIME(6) NULL AFTER fine_amount;
ALTER TABLE payments ADD CONSTRAINT ck_payments_fine CHECK (fine_amount >= 0 AND fine_amount < amount_due);
ALTER TABLE payments ADD INDEX ix_payments_fine (status, fine_amount);

CREATE TABLE message_templates (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  code       VARCHAR(40)  NOT NULL,
  language   VARCHAR(5)   NOT NULL,
  subject    VARCHAR(200) NOT NULL,
  body       TEXT         NOT NULL,
  updated_by VARCHAR(40)  NULL,
  created_at DATETIME(6)  NOT NULL,
  updated_at DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uq_message_templates UNIQUE (code, language)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE campaigns (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  kind         VARCHAR(12)  NOT NULL,
  occasion     VARCHAR(20)  NOT NULL,
  title        VARCHAR(120) NOT NULL,
  subject      VARCHAR(200) NULL,
  body         TEXT         NULL,
  audience     VARCHAR(12)  NOT NULL,
  group_id     BIGINT       NULL,
  whatsapp     BOOLEAN      NOT NULL DEFAULT TRUE,
  email        BOOLEAN      NOT NULL DEFAULT TRUE,
  scheduled_at DATETIME(6)  NOT NULL,
  status       VARCHAR(12)  NOT NULL DEFAULT 'SCHEDULED',
  recipients   INT          NOT NULL DEFAULT 0,
  created_by   VARCHAR(40)  NOT NULL,
  processed_at DATETIME(6)  NULL,
  error_message VARCHAR(255) NULL,
  created_at   DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_campaigns_group FOREIGN KEY (group_id) REFERENCES bc_groups (id),
  CONSTRAINT ck_campaigns_kind CHECK (kind IN ('GREETING', 'BROADCAST')),
  CONSTRAINT ck_campaigns_audience CHECK (audience IN ('ALL', 'GROUP', 'MEMBERS')),
  CONSTRAINT ck_campaigns_status CHECK (status IN ('SCHEDULED', 'PROCESSING', 'DONE', 'CANCELLED', 'FAILED')),
  INDEX ix_campaigns_due (status, scheduled_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE campaign_members (
  campaign_id BIGINT NOT NULL,
  member_id   BIGINT NOT NULL,
  PRIMARY KEY (campaign_id, member_id),
  CONSTRAINT fk_campaign_members_campaign FOREIGN KEY (campaign_id) REFERENCES campaigns (id) ON DELETE CASCADE,
  CONSTRAINT fk_campaign_members_member FOREIGN KEY (member_id) REFERENCES members (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE message_log (
  id                  BIGINT       NOT NULL AUTO_INCREMENT,
  message_type        VARCHAR(30)  NOT NULL,
  channel             VARCHAR(20)  NOT NULL,
  provider            VARCHAR(30)  NULL,
  member_id           BIGINT       NULL,
  member_name         VARCHAR(80)  NOT NULL,
  phone               VARCHAR(20)  NULL,
  email               VARCHAR(160) NULL,
  group_id            BIGINT       NULL,
  group_name          VARCHAR(80)  NULL,
  collection_id       BIGINT       NULL,
  campaign_id         BIGINT       NULL,
  language            VARCHAR(5)   NOT NULL,
  subject             VARCHAR(200) NULL,
  message             TEXT         NOT NULL,
  status              VARCHAR(12)  NOT NULL,
  retries             INT          NOT NULL DEFAULT 0,
  max_retries         INT          NOT NULL DEFAULT 3,
  next_attempt_at     DATETIME(6)  NOT NULL,
  locked_at           DATETIME(6)  NULL,
  sent_at             DATETIME(6)  NULL,
  provider_message_id VARCHAR(120) NULL,
  error_message       VARCHAR(500) NULL,
  created_by          VARCHAR(40)  NOT NULL DEFAULT 'system',
  dedupe_key          VARCHAR(150) NOT NULL,
  created_at          DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uq_message_log_dedupe UNIQUE (dedupe_key),
  CONSTRAINT fk_message_log_member FOREIGN KEY (member_id) REFERENCES members (id) ON DELETE SET NULL,
  CONSTRAINT fk_message_log_group FOREIGN KEY (group_id) REFERENCES bc_groups (id) ON DELETE SET NULL,
  CONSTRAINT ck_message_log_status CHECK (status IN ('QUEUED', 'SENDING', 'SENT', 'DELIVERED', 'FAILED')),
  INDEX ix_message_log_dispatch (status, next_attempt_at),
  INDEX ix_message_log_created (created_at),
  INDEX ix_message_log_group (group_id, created_at),
  INDEX ix_message_log_member (member_id, created_at),
  INDEX ix_message_log_type (message_type, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE job_runs (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  job_name     VARCHAR(40)  NOT NULL,
  run_date     DATE         NOT NULL,
  status       VARCHAR(12)  NOT NULL,
  started_at   DATETIME(6)  NOT NULL,
  completed_at DATETIME(6)  NULL,
  details      VARCHAR(500) NULL,
  PRIMARY KEY (id),
  CONSTRAINT uq_job_runs UNIQUE (job_name, run_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

INSERT INTO settings (setting_key, setting_value, updated_at) VALUES
  ('messaging.whatsapp.enabled', 'true', UTC_TIMESTAMP(6)),
  ('messaging.email.enabled', 'true', UTC_TIMESTAMP(6)),
  ('messaging.whatsapp.provider', 'meta', UTC_TIMESTAMP(6)),
  ('messaging.timezone', 'Asia/Kolkata', UTC_TIMESTAMP(6)),
  ('messaging.default.language', 'EN', UTC_TIMESTAMP(6)),
  ('reminder.time', '09:00', UTC_TIMESTAMP(6)),
  ('reminder.bc.days.before', '1', UTC_TIMESTAMP(6)),
  ('reminder.due.days.before', '0', UTC_TIMESTAMP(6)),
  ('reminder.final.days.after', '1', UTC_TIMESTAMP(6)),
  ('fine.enabled', 'true', UTC_TIMESTAMP(6)),
  ('fine.amount', '1000', UTC_TIMESTAMP(6)),
  ('retry.count', '3', UTC_TIMESTAMP(6)),
  ('report.monthly.enabled', 'true', UTC_TIMESTAMP(6)),
  ('report.monthly.emails', '', UTC_TIMESTAMP(6));

-- English
INSERT INTO message_templates (code, language, subject, body, created_at, updated_at) VALUES
('BC_REMINDER', 'EN', 'BC meeting tomorrow - {BCName}',
 'Reminder\n\nYour BC meeting is tomorrow.\n\nBC Name:\n{BCName}\n\nDate:\n{BCDate}\n\nPlease attend the meeting.', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('BC_DAY', 'EN', 'Today is your BC meeting - {BCName}',
 'Reminder\n\nToday is your BC Meeting.\n\nBC Name:\n{BCName}\n\nDate:\n{BCDate}\n\nPlease attend today''s BC meeting.', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('WINNER', 'EN', 'BC winner - {BCName}',
 'Congratulations!\n\nWinner for this month''s BC\n\nName:\n{WinnerName}\n\nSeat Number:\n{SeatNo}\n\nBC:\n{BCName}\n\nCongratulations to the winner.', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('DUE_REMINDER', 'EN', 'BC payment pending - {BCName}',
 'Reminder\n\nYour BC payment is still pending.\n\nPlease complete your payment today.\n\nAmount Due:\n₹{Amount}', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('FINAL_REMINDER', 'EN', 'FINAL REMINDER - BC payment overdue - {BCName}',
 'FINAL REMINDER\n\nYour BC payment is overdue.\n\nFine Amount:\n₹{FineAmount}\n\nCurrent Due:\n₹{TotalDue}\n\nPlease pay immediately.', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('MONTHLY_REPORT', 'EN', 'Monthly BC report - {Month}',
 'Monthly summary for {Month}.', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('GREETING_DIWALI', 'EN', 'Happy Diwali from {Organization}',
 'Dear {MemberName},\n\nWishing you and your family a very happy and prosperous Diwali.\n\n{Organization}', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('GREETING_SANKRANTI', 'EN', 'Happy Sankranti from {Organization}',
 'Dear {MemberName},\n\nWishing you and your family a joyful Sankranti.\n\n{Organization}', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('GREETING_CHRISTMAS', 'EN', 'Merry Christmas from {Organization}',
 'Dear {MemberName},\n\nWishing you and your family a very Merry Christmas.\n\n{Organization}', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('GREETING_EID', 'EN', 'Eid Mubarak from {Organization}',
 'Dear {MemberName},\n\nEid Mubarak! Wishing you and your family peace and happiness.\n\n{Organization}', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('GREETING_NEW_YEAR', 'EN', 'Happy New Year from {Organization}',
 'Dear {MemberName},\n\nWishing you and your family a happy and healthy New Year.\n\n{Organization}', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('GREETING_BIRTHDAY', 'EN', 'Happy Birthday from {Organization}',
 'Dear {MemberName},\n\nWishing you a very happy birthday.\n\n{Organization}', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('GREETING_ANNIVERSARY', 'EN', 'Happy Anniversary from {Organization}',
 'Dear {MemberName},\n\nWishing you a very happy anniversary.\n\n{Organization}', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6));

-- Kannada
INSERT INTO message_templates (code, language, subject, body, created_at, updated_at) VALUES
('BC_REMINDER', 'KN', 'ನಾಳೆ ಬಿಸಿ ಸಭೆ - {BCName}',
 'ನೆನಪಿಸುವಿಕೆ\n\nನಿಮ್ಮ ಬಿಸಿ ಸಭೆ ನಾಳೆ ಇದೆ.\n\nಬಿಸಿ ಹೆಸರು:\n{BCName}\n\nದಿನಾಂಕ:\n{BCDate}\n\nದಯವಿಟ್ಟು ಸಭೆಗೆ ಹಾಜರಾಗಿ.', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('BC_DAY', 'KN', 'ಇಂದು ನಿಮ್ಮ ಬಿಸಿ ಸಭೆ - {BCName}',
 'ನೆನಪಿಸುವಿಕೆ\n\nಇಂದು ನಿಮ್ಮ ಬಿಸಿ ಸಭೆ.\n\nಬಿಸಿ ಹೆಸರು:\n{BCName}\n\nದಿನಾಂಕ:\n{BCDate}\n\nದಯವಿಟ್ಟು ಇಂದಿನ ಸಭೆಗೆ ಹಾಜರಾಗಿ.', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('WINNER', 'KN', 'ಬಿಸಿ ವಿಜೇತರು - {BCName}',
 'ಅಭಿನಂದನೆಗಳು!\n\nಈ ತಿಂಗಳ ಬಿಸಿ ವಿಜೇತರು\n\nಹೆಸರು:\n{WinnerName}\n\nಸೀಟ್ ಸಂಖ್ಯೆ:\n{SeatNo}\n\nಬಿಸಿ:\n{BCName}\n\nವಿಜೇತರಿಗೆ ಅಭಿನಂದನೆಗಳು.', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('DUE_REMINDER', 'KN', 'ಬಿಸಿ ಪಾವತಿ ಬಾಕಿ - {BCName}',
 'ನೆನಪಿಸುವಿಕೆ\n\nನಿಮ್ಮ ಬಿಸಿ ಪಾವತಿ ಇನ್ನೂ ಬಾಕಿ ಇದೆ.\n\nದಯವಿಟ್ಟು ಇಂದೇ ಪಾವತಿಸಿ.\n\nಬಾಕಿ ಮೊತ್ತ:\n₹{Amount}', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('FINAL_REMINDER', 'KN', 'ಅಂತಿಮ ಜ್ಞಾಪನೆ - ಬಿಸಿ ಪಾವತಿ ಮೀರಿದೆ - {BCName}',
 'ಅಂತಿಮ ಜ್ಞಾಪನೆ\n\nನಿಮ್ಮ ಬಿಸಿ ಪಾವತಿ ಬಾಕಿ ಮೀರಿದೆ.\n\nದಂಡ ಮೊತ್ತ:\n₹{FineAmount}\n\nಪ್ರಸ್ತುತ ಬಾಕಿ:\n₹{TotalDue}\n\nದಯವಿಟ್ಟು ತಕ್ಷಣ ಪಾವತಿಸಿ.', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6));

-- Marathi
INSERT INTO message_templates (code, language, subject, body, created_at, updated_at) VALUES
('BC_REMINDER', 'MR', 'उद्या बीसी बैठक - {BCName}',
 'स्मरणपत्र\n\nतुमची बीसी बैठक उद्या आहे.\n\nबीसी नाव:\n{BCName}\n\nतारीख:\n{BCDate}\n\nकृपया बैठकीला उपस्थित रहा.', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('BC_DAY', 'MR', 'आज तुमची बीसी बैठक - {BCName}',
 'स्मरणपत्र\n\nआज तुमची बीसी बैठक आहे.\n\nबीसी नाव:\n{BCName}\n\nतारीख:\n{BCDate}\n\nकृपया आजच्या बैठकीला उपस्थित रहा.', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('WINNER', 'MR', 'बीसी विजेता - {BCName}',
 'अभिनंदन!\n\nया महिन्याच्या बीसीचे विजेते\n\nनाव:\n{WinnerName}\n\nसीट क्रमांक:\n{SeatNo}\n\nबीसी:\n{BCName}\n\nविजेत्याचे अभिनंदन.', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('DUE_REMINDER', 'MR', 'बीसी हप्ता बाकी - {BCName}',
 'स्मरणपत्र\n\nतुमचा बीसी हप्ता अजून बाकी आहे.\n\nकृपया आजच भरा.\n\nबाकी रक्कम:\n₹{Amount}', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
('FINAL_REMINDER', 'MR', 'अंतिम स्मरणपत्र - बीसी हप्ता थकीत - {BCName}',
 'अंतिम स्मरणपत्र\n\nतुमचा बीसी हप्ता थकीत आहे.\n\nदंड रक्कम:\n₹{FineAmount}\n\nसध्याची देय रक्कम:\n₹{TotalDue}\n\nकृपया त्वरित भरा.', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6));
