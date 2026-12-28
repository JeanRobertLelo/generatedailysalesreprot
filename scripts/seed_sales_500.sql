-- Développement uniquement. Chaque exécution ajoute 500 ventes pour hier.
INSERT INTO sales (product_name, amount, sale_date, customer_name, region)
SELECT
    'Produit ' || (1 + (n - 1) % 37),
    round((5 + random() * 995)::numeric, 2),
    (CURRENT_TIMESTAMP AT TIME ZONE 'Europe/Paris')::date - 1,
    'Client ' || lpad(n::text, 3, '0'),
    (ARRAY['North', 'South', 'East', 'West', 'Central'])[1 + (n - 1) % 5]
FROM generate_series(1, 500) AS series(n);
