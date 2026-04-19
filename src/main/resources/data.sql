-- Sample data for testing
INSERT INTO carts (id) VALUES (1);

INSERT INTO cart_items (id, product_id, name, unit_price, quantity, cart_id) VALUES (1, 'PROD-001', 'Camiseta Básica', 49.90, 2, 1);
INSERT INTO cart_items (id, product_id, name, unit_price, quantity, cart_id) VALUES (2, 'PROD-002', 'Calça Jeans', 129.90, 1, 1);
INSERT INTO cart_items (id, product_id, name, unit_price, quantity, cart_id) VALUES (3, 'PROD-003', 'Tênis Esportivo', 199.90, 1, 1);

-- Reset sequences to avoid ID conflicts with auto-generation
ALTER TABLE carts ALTER COLUMN id RESTART WITH 100;
ALTER TABLE cart_items ALTER COLUMN id RESTART WITH 100;
