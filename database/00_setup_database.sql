-- =============================================================
-- Academic ERP - Use Case 6.2 (CRUD Fee Details)
-- One-time setup: creates the databases and the application user.
-- Run as MySQL root:  mysql -u root -p < 00_setup_database.sql
-- =============================================================
CREATE DATABASE IF NOT EXISTS academic_erp_fees
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- Separate database used only by the automated test-suite (mvn test)
CREATE DATABASE IF NOT EXISTS academic_erp_fees_test
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- Local development password. Choose your own here and put the same value in .env (DB_PASSWORD).
CREATE USER IF NOT EXISTS 'erp_app'@'localhost' IDENTIFIED BY 'ErpApp@2026';
CREATE USER IF NOT EXISTS 'erp_app'@'127.0.0.1' IDENTIFIED BY 'ErpApp@2026';

GRANT ALL PRIVILEGES ON academic_erp_fees.*      TO 'erp_app'@'localhost';
GRANT ALL PRIVILEGES ON academic_erp_fees_test.* TO 'erp_app'@'localhost';
GRANT ALL PRIVILEGES ON academic_erp_fees.*      TO 'erp_app'@'127.0.0.1';
GRANT ALL PRIVILEGES ON academic_erp_fees_test.* TO 'erp_app'@'127.0.0.1';
FLUSH PRIVILEGES;
