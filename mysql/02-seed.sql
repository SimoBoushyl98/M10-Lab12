-- LAB 12 – étape 4 : jeu de données identique pour chaque scénario (relancé par scripts/reset_db.sh).
-- 3 produits de l'énoncé + 47 produits générés = 50 lignes : GET /api/products renvoie un tableau de 50 objets.
TRUNCATE TABLE products;

INSERT INTO products (name, price) VALUES
    ('Produit A', 10.99),
    ('Produit B', 15.49),
    ('Produit C', 7.25);

-- Produits 4 à 50 générés par une CTE récursive (prix et stock déterministes)
INSERT INTO products (name, description, price, quantity)
WITH RECURSIVE seq (n) AS (SELECT 4 UNION ALL SELECT n + 1 FROM seq WHERE n < 50)
SELECT CONCAT('Produit ', n), CONCAT('Produit de test numéro ', n), ROUND(5 + (n * 7.31) % 95, 2), (n * 13) % 100
FROM seq;
