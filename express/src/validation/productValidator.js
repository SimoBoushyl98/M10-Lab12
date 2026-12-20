// Validation et normalisation du corps JSON d'un produit (POST et PUT partagent les mêmes règles).

// Bornes imposées par les colonnes MySQL : VARCHAR(255), DECIMAL(10,2) et INT signé.
const NAME_MAX_LENGTH = 255;
const PRICE_MAX = 99999999.99;
const QUANTITY_MAX = 2147483647;

/**
 * Valide le corps d'une requête POST/PUT et renvoie les données prêtes à être enregistrées.
 * @param {unknown} body Corps JSON reçu (undefined si aucun corps JSON n'a été envoyé).
 * @returns {{ errors: Record<string, string> | null, product: { name: string, description: string|null, price: number, quantity: number } | null }}
 *   `errors` vaut null quand tout est valide ; sinon `product` vaut null.
 */
function validateProductInput(body) {
  // Sans corps JSON (Content-Type absent), on valide un objet vide pour lister les champs manquants.
  const input = body === undefined ? {} : body;
  if (input === null || typeof input !== 'object' || Array.isArray(input)) {
    return { errors: { body: 'Le corps de la requête doit être un objet JSON' }, product: null };
  }

  const errors = {};
  const { name, description, price, quantity } = input;

  // ── name : chaîne obligatoire, non vide après suppression des espaces ──
  if (name === undefined || name === null) {
    errors.name = 'Le nom est obligatoire';
  } else if (typeof name !== 'string') {
    errors.name = 'Le nom doit être une chaîne de caractères';
  } else if (name.trim() === '') {
    errors.name = 'Le nom ne doit pas être vide';
  } else if (name.trim().length > NAME_MAX_LENGTH) {
    errors.name = `Le nom ne doit pas dépasser ${NAME_MAX_LENGTH} caractères`;
  }

  // ── description : facultative, chaîne ou null ──
  if (description !== undefined && description !== null && typeof description !== 'string') {
    errors.description = 'La description doit être une chaîne de caractères ou null';
  }

  // ── price : nombre JSON obligatoire (une chaîne "79.99" est refusée) ──
  if (price === undefined || price === null) {
    errors.price = 'Le prix est obligatoire';
  } else if (typeof price !== 'number' || !Number.isFinite(price)) {
    errors.price = 'Le prix doit être un nombre';
  } else if (price < 0) {
    errors.price = 'Le prix doit être supérieur ou égal à 0';
  } else if (price > PRICE_MAX) {
    errors.price = `Le prix ne doit pas dépasser ${PRICE_MAX}`;
  }

  // ── quantity : entier facultatif, 0 par défaut ──
  if (quantity !== undefined && quantity !== null) {
    if (typeof quantity !== 'number' || !Number.isInteger(quantity)) {
      errors.quantity = 'La quantité doit être un nombre entier';
    } else if (quantity < 0) {
      errors.quantity = 'La quantité doit être supérieure ou égale à 0';
    } else if (quantity > QUANTITY_MAX) {
      errors.quantity = `La quantité ne doit pas dépasser ${QUANTITY_MAX}`;
    }
  }

  if (Object.keys(errors).length > 0) {
    return { errors, product: null };
  }

  return {
    errors: null,
    product: {
      name: name.trim(),
      description: description ?? null,
      // Arrondi à 2 décimales comme DECIMAL(10,2), pour que le dépôt mémoire se comporte comme MySQL.
      price: Math.round(price * 100) / 100,
      quantity: quantity ?? 0,
    },
  };
}

module.exports = { validateProductInput, NAME_MAX_LENGTH, PRICE_MAX, QUANTITY_MAX };
