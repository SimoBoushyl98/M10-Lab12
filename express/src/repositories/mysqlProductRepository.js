// Dépôt de produits MySQL (mysql2/promise) : requêtes préparées sur la table `products`.

// Colonnes exposées par l'API : les horodatages created_at/updated_at restent internes.
const SELECT_COLUMNS = 'SELECT id, name, description, price, quantity FROM products';

/**
 * Convertit une ligne MySQL en objet JSON de l'API.
 * mysql2 renvoie DECIMAL sous forme de chaîne ("79.99") : on la convertit en nombre.
 * @param {{ id: number|string, name: string, description: string|null, price: string|number, quantity: number }} row
 */
function toProduct(row) {
  return {
    id: Number(row.id),
    name: row.name,
    description: row.description,
    price: Number(row.price),
    quantity: Number(row.quantity),
  };
}

/**
 * Échappe les jokers de LIKE (%, _ et \) pour que le filtre par nom soit une recherche littérale.
 * @param {string} value
 */
function escapeLike(value) {
  return value.replace(/[\\%_]/g, (char) => `\\${char}`);
}

/** Accès aux produits via un pool de connexions mysql2. */
class MysqlProductRepository {
  /** @param {import('mysql2/promise').Pool} pool */
  constructor(pool) {
    this.pool = pool;
  }

  /**
   * Liste les produits triés par id croissant, filtrés éventuellement par nom.
   * @param {{ name?: string }} [filters] `name` : sous-chaîne recherchée, insensible à la casse.
   */
  async findAll({ name } = {}) {
    // LOWER() des deux côtés rend le filtre insensible à la casse quelle que soit la collation de la table.
    if (name) {
      const [rows] = await this.pool.execute(
        `${SELECT_COLUMNS} WHERE LOWER(name) LIKE LOWER(?) ORDER BY id ASC`,
        [`%${escapeLike(name)}%`],
      );
      return rows.map(toProduct);
    }
    const [rows] = await this.pool.execute(`${SELECT_COLUMNS} ORDER BY id ASC`);
    return rows.map(toProduct);
  }

  /** @returns {Promise<object|null>} Le produit, ou null s'il n'existe pas. */
  async findById(id) {
    const [rows] = await this.pool.execute(`${SELECT_COLUMNS} WHERE id = ?`, [id]);
    return rows.length > 0 ? toProduct(rows[0]) : null;
  }

  /** @returns {Promise<object>} Le produit créé, relu en base pour renvoyer les valeurs réellement stockées. */
  async create({ name, description, price, quantity }) {
    const [result] = await this.pool.execute(
      'INSERT INTO products (name, description, price, quantity) VALUES (?, ?, ?, ?)',
      [name, description, price, quantity],
    );
    return this.findById(result.insertId);
  }

  /** @returns {Promise<object|null>} Le produit mis à jour, ou null s'il n'existe pas. */
  async update(id, { name, description, price, quantity }) {
    // affectedRows compte les lignes trouvées (option FOUND_ROWS de mysql2), même si les valeurs sont identiques.
    const [result] = await this.pool.execute(
      'UPDATE products SET name = ?, description = ?, price = ?, quantity = ? WHERE id = ?',
      [name, description, price, quantity, id],
    );
    if (result.affectedRows === 0) {
      return null;
    }
    return this.findById(id);
  }

  /** @returns {Promise<boolean>} true si un produit a été supprimé. */
  async delete(id) {
    const [result] = await this.pool.execute('DELETE FROM products WHERE id = ?', [id]);
    return result.affectedRows > 0;
  }
}

module.exports = { MysqlProductRepository, toProduct };
