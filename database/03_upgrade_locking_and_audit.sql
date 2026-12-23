-- =============================================================
-- Upgrades a database created before optimistic locking and the audit trail were added.
-- Keeps all existing data. Run once; fresh installs do NOT need it (01_schema.sql includes it).
-- =============================================================
ALTER TABLE fees ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

CREATE TABLE fee_audit (
    audit_id         BIGINT       NOT NULL AUTO_INCREMENT,
    fee_id           BIGINT       NOT NULL,
    action           VARCHAR(10)  NOT NULL,
    actor_email      VARCHAR(120) NOT NULL,
    before_snapshot  JSON         NULL,
    after_snapshot   JSON         NULL,
    created_at       DATETIME(6)  NOT NULL,
    CONSTRAINT pk_fee_audit PRIMARY KEY (audit_id),
    CONSTRAINT ck_fee_audit_action CHECK (action IN ('CREATE', 'UPDATE', 'DELETE'))
) ENGINE = InnoDB;

CREATE INDEX idx_fee_audit_fee ON fee_audit (fee_id, created_at);
