// Création de la table `products` et insertion des produits de démonstration au démarrage.

// Schéma partagé avec l'API Spring Boot et Laravel (même table, mêmes colonnes).
const CREATE_PRODUCTS_TABLE = `
  CREATE TABLE IF NOT EXISTS products (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT NULL,
    price DECIMAL(10,2) NOT NULL,
    quantity INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
  )`;

/** Produits insérés quand la table est vide, pour que GET /api/products renvoie tout de suite des données. */
const DEMO_PRODUCTS = [
  { name: 'Ordinateur portable Lenovo', description: 'Ordinateur portable 15 pouces, 16 Go de RAM, SSD 512 Go', price: 8500.0, quantity: 10 },
  { name: 'Samsung Galaxy S24', description: 'Smartphone Android 6,2 pouces, 256 Go', price: 9800.0, quantity: 20 },
  { name: 'Casque Sony WH-1000XM5', description: 'Casque Bluetooth à réduction de bruit active', price: 3290.0, quantity: 30 },
  { name: 'Clavier Logitech K380', description: 'Clavier Bluetooth compact multi-appareils', price: 450.0, quantity: 80 },
];

/**
 * Crée la table `products` si elle n'existe pas encore.
 * @param {import('mysql2/promise').Pool} pool
 */
async function ensureSchema(pool) {
  await pool.query(CREATE_PRODUCTS_TABLE);
}

/**
 * Insère les produits de démonstration uniquement si la table est vide.
 * @param {import('mysql2/promise').Pool} pool
 * @returns {Promise<number>} Nombre de produits insérés (0 si la table contenait déjà des données).
 */
async function seedDemoProducts(pool) {
  const [[{ total }]] = await pool.query('SELECT COUNT(*) AS total FROM products');
  if (Number(total) > 0) {
    return 0;
  }

  // Une seule requête multi-lignes : insertion atomique des 4 produits.
  const values = DEMO_PRODUCTS.map((p) => [p.name, p.description, p.price, p.quantity]);
  await pool.query('INSERT INTO products (name, description, price, quantity) VALUES ?', [values]);
  return DEMO_PRODUCTS.length;
}

module.exports = { ensureSchema, seedDemoProducts, DEMO_PRODUCTS, CREATE_PRODUCTS_TABLE };
