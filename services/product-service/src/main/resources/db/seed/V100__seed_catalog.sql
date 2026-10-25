-- Demo data: 6 categories and 10,000 products generated with a recursive CTE.
INSERT INTO categories (id, name, slug, description, created_at) VALUES
  (1, 'Electronics', 'electronics', 'Phones, audio, gadgets', NOW(6)),
  (2, 'Fashion', 'fashion', 'Clothing and accessories', NOW(6)),
  (3, 'Home & Kitchen', 'home-kitchen', 'Furniture, decor, appliances', NOW(6)),
  (4, 'Books', 'books', 'Fiction, non-fiction, technical', NOW(6)),
  (5, 'Sports', 'sports', 'Fitness and outdoor gear', NOW(6)),
  (6, 'Beauty', 'beauty', 'Skincare and grooming', NOW(6));

SET SESSION cte_max_recursion_depth = 20000;

INSERT INTO products (sku, name, description, price, stock_quantity, image_url, category_id, active,
                      created_at, updated_at, version)
WITH RECURSIVE seq (n) AS (
    SELECT 1
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 10000
)
SELECT CONCAT('SKU-', LPAD(n, 6, '0')),
       CONCAT(ELT(1 + MOD(n, 8), 'Wireless', 'Smart', 'Classic', 'Pro', 'Ultra', 'Eco', 'Compact', 'Premium'), ' ',
              ELT(1 + MOD(n, 6), 'Headphones', 'Shirt', 'Blender', 'Novel', 'Dumbbells', 'Moisturizer'), ' ', n),
       CONCAT('High quality ',
              ELT(1 + MOD(n, 6), 'audio device with noise cancellation', 'cotton apparel for everyday wear',
                  'kitchen appliance with stainless steel blades', 'paperback book from a bestselling author',
                  'fitness equipment for home workouts', 'skincare product for daily hydration'),
              '. Model number ', n, '.'),
       ROUND(199 + MOD(n * 37, 9800) + MOD(n, 100) / 100, 2),
       MOD(n * 13, 500),
       NULL,
       1 + MOD(n, 6),
       b'1',
       NOW(6), NOW(6), 0
FROM seq;
