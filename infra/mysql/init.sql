-- One database per microservice (database-per-service pattern)
CREATE DATABASE IF NOT EXISTS user_db;
CREATE DATABASE IF NOT EXISTS product_db;
CREATE DATABASE IF NOT EXISTS order_db;
CREATE DATABASE IF NOT EXISTS payment_db;
GRANT ALL PRIVILEGES ON user_db.*    TO 'ecom'@'%';
GRANT ALL PRIVILEGES ON product_db.* TO 'ecom'@'%';
GRANT ALL PRIVILEGES ON order_db.*   TO 'ecom'@'%';
GRANT ALL PRIVILEGES ON payment_db.* TO 'ecom'@'%';
FLUSH PRIVILEGES;
