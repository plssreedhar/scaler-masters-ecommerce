-- Run once against the RDS instance as the master user (infra/aws/init-rds.sh does this).
-- Same layout as local infra/mysql/init.sql: one database per microservice, one app user.
CREATE DATABASE IF NOT EXISTS user_db;
CREATE DATABASE IF NOT EXISTS product_db;
CREATE DATABASE IF NOT EXISTS order_db;
CREATE DATABASE IF NOT EXISTS payment_db;
CREATE USER IF NOT EXISTS '__APP_USER__'@'%' IDENTIFIED BY '__APP_PASSWORD__';
GRANT ALL PRIVILEGES ON user_db.*    TO '__APP_USER__'@'%';
GRANT ALL PRIVILEGES ON product_db.* TO '__APP_USER__'@'%';
GRANT ALL PRIVILEGES ON order_db.*   TO '__APP_USER__'@'%';
GRANT ALL PRIVILEGES ON payment_db.* TO '__APP_USER__'@'%';
FLUSH PRIVILEGES;
