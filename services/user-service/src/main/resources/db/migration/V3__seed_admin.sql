-- Dev/demo admin account so catalog write endpoints (ADMIN only) can be used.
-- Email: admin@ecom.local  Password: Admin@12345  -- CHANGE/REMOVE before any real deployment.
INSERT INTO users (email, password_hash, full_name, phone, role, status, created_at, updated_at, version)
VALUES ('admin@ecom.local', '$2a$10$tLNw.OnzPvQY9iLo.7cAMezpCUQnZrzzILP2lCTXeFexf7bbxUbrO', 'Platform Admin', NULL, 'ADMIN', 'ACTIVE', NOW(6), NOW(6), 0);
