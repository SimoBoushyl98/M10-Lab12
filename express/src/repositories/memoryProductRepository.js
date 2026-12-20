// Dépôt de produits en mémoire : même interface que le dépôt MySQL, utilisé par les tests Mocha.

/** Stocke les produits dans une Map ; les ids sont auto-incrémentés comme en base. */
class MemoryProductRepository {
  /**
   * @param {Array<{ name: string, description?: string|null, price: number, quantity?: number }>} [initialProducts]
   *   Produits insérés au démarrage (ids attribués à partir de 1).
   */
  constructor(initialProducts = []) {
    this.products = new Map();
    this.nextId = 1;
    for (const product of initialProducts) {
      this.insert(product);
    }
  }

  /** Insère un produit de manière synchrone (utilisé par le constructeur et par create). */
  insert({ name, description = null, price, quantity = 0 }) {
    const product = { id: this.nextId++, name, description, price, quantity };
    this.products.set(product.id, product);
    return { ...product };
  }

  /**
   * Liste les produits triés par id croissant, filtrés éventuellement par nom.
   * @param {{ name?: string }} [filters] `name` : sous-chaîne recherchée, insensible à la casse.
   * @returns {Promise<Array<object>>}
   */
  async findAll({ name } = {}) {
    const needle = name ? name.toLowerCase() : '';
    return [...this.products.values()]
      .filter((product) => product.name.toLowerCase().includes(needle))
      .sort((a, b) => a.id - b.id)
      .map((product) => ({ ...product }));
  }

  /**
   * @param {number} id
   * @returns {Promise<object|null>} Le produit, ou null s'il n'existe pas.
   */
  async findById(id) {
    const product = this.products.get(id);
    return product ? { ...product } : null;
  }

  /**
   * @param {{ name: string, description: string|null, price: number, quantity: number }} data Données déjà validées.
   * @returns {Promise<object>} Le produit créé avec son id.
   */
  async create(data) {
    return this.insert(data);
  }

  /**
   * Remplace entièrement un produit existant.
   * @returns {Promise<object|null>} Le produit mis à jour, ou null s'il n'existe pas.
   */
  async update(id, data) {
    if (!this.products.has(id)) {
      return null;
    }
    const product = { id, ...data };
    this.products.set(id, product);
    return { ...product };
  }

  /**
   * @returns {Promise<boolean>} true si un produit a été supprimé.
   */
  async delete(id) {
    return this.products.delete(id);
  }
}

module.exports = { MemoryProductRepository };
