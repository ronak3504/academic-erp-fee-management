-- =============================================================
-- Academic ERP - Use Case 6.2 (CRUD Fee Details)
-- Schema (MySQL 8, InnoDB). Re-runnable: drops and recreates tables.
-- =============================================================
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS fee_audit;
DROP TABLE IF EXISTS fees;
DROP TABLE IF EXISTS students;
DROP TABLE IF EXISTS employees;
DROP TABLE IF EXISTS domains;
SET FOREIGN_KEY_CHECKS = 1;

-- Academic programme / domain (e.g. M.Tech CSE)
CREATE TABLE domains (
    domain_id    INT          NOT NULL AUTO_INCREMENT,
    domain_name  VARCHAR(100) NOT NULL,
    CONSTRAINT pk_domains PRIMARY KEY (domain_id),
    CONSTRAINT uk_domains_name UNIQUE (domain_name)
) ENGINE = InnoDB;

-- Minimal student record (only what Use Case 6.2 needs)
CREATE TABLE students (
    student_id    INT          NOT NULL AUTO_INCREMENT,
    roll_number   VARCHAR(20)  NOT NULL,
    student_name  VARCHAR(100) NOT NULL,
    domain_id     INT          NOT NULL,
    CONSTRAINT pk_students PRIMARY KEY (student_id),
    CONSTRAINT uk_students_roll_number UNIQUE (roll_number),
    CONSTRAINT fk_students_domain FOREIGN KEY (domain_id)
        REFERENCES domains (domain_id) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE = InnoDB;

CREATE INDEX idx_students_domain ON students (domain_id);

-- Employees who can log in. Only department = 'ACCOUNTS' may manage fees.
CREATE TABLE employees (
    employee_id    INT          NOT NULL AUTO_INCREMENT,
    employee_code  VARCHAR(20)  NOT NULL,
    full_name      VARCHAR(100) NOT NULL,
    email          VARCHAR(120) NOT NULL,
    password_hash  VARCHAR(100) NOT NULL,              -- BCrypt hash, never plain text
    department     VARCHAR(30)  NOT NULL,
    active         BIT(1)       NOT NULL DEFAULT b'1',
    CONSTRAINT pk_employees PRIMARY KEY (employee_id),
    CONSTRAINT uk_employees_code  UNIQUE (employee_code),
    CONSTRAINT uk_employees_email UNIQUE (email),
    CONSTRAINT ck_employees_department CHECK (department IN
        ('ACCOUNTS', 'ACADEMICS', 'ADMINISTRATION', 'HOSTEL', 'PLACEMENT'))
) ENGINE = InnoDB;

-- One row = one fee charged to one student.
-- A domain-wide assignment creates one row per student of that domain.
CREATE TABLE fees (
    fee_id            BIGINT        NOT NULL AUTO_INCREMENT,
    student_id        INT           NOT NULL,
    fee_category      VARCHAR(30)   NOT NULL,
    description       VARCHAR(150)  NOT NULL,
    amount            DECIMAL(10,2) NOT NULL,
    assignment_scope  VARCHAR(12)   NOT NULL,           -- INDIVIDUAL or DOMAIN
    created_by        INT           NOT NULL,
    created_at        DATETIME(6)   NOT NULL,
    updated_at        DATETIME(6)   NULL,
    version           BIGINT        NOT NULL DEFAULT 0, -- optimistic lock (JPA @Version)
    CONSTRAINT pk_fees PRIMARY KEY (fee_id),
    CONSTRAINT fk_fees_student FOREIGN KEY (student_id)
        REFERENCES students (student_id) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_fees_created_by FOREIGN KEY (created_by)
        REFERENCES employees (employee_id) ON UPDATE CASCADE ON DELETE RESTRICT,
    -- prevents assigning the same fee (category + description) twice to a student
    CONSTRAINT uk_fees_student_category_description
        UNIQUE (student_id, fee_category, description),
    CONSTRAINT ck_fees_amount_positive CHECK (amount > 0),
    CONSTRAINT ck_fees_category CHECK (fee_category IN
        ('TUITION', 'HOSTEL', 'MESS', 'LIBRARY', 'EXAMINATION', 'LABORATORY', 'TRANSPORT', 'MISCELLANEOUS')),
    CONSTRAINT ck_fees_scope CHECK (assignment_scope IN ('INDIVIDUAL', 'DOMAIN'))
) ENGINE = InnoDB;

CREATE INDEX idx_fees_category ON fees (fee_category);
CREATE INDEX idx_fees_created_at ON fees (created_at);

-- Append-only history of every fee change, written in the same transaction as the change.
-- fee_id is deliberately not a foreign key: the history must outlive a deleted fee.
CREATE TABLE fee_audit (
    audit_id         BIGINT       NOT NULL AUTO_INCREMENT,
    fee_id           BIGINT       NOT NULL,
    action           VARCHAR(10)  NOT NULL,
    actor_email      VARCHAR(120) NOT NULL,
    before_snapshot  JSON         NULL,                 -- NULL for CREATE
    after_snapshot   JSON         NULL,                 -- NULL for DELETE
    created_at       DATETIME(6)  NOT NULL,
    CONSTRAINT pk_fee_audit PRIMARY KEY (audit_id),
    CONSTRAINT ck_fee_audit_action CHECK (action IN ('CREATE', 'UPDATE', 'DELETE'))
) ENGINE = InnoDB;

CREATE INDEX idx_fee_audit_fee ON fee_audit (fee_id, created_at);
