// Middleware de sécurité (exercice 2) : les requêtes d'écriture exigent « Authorization: Bearer <API_KEY> ».
const crypto = require('node:crypto');

// Seules les opérations qui modifient des données sont protégées ; GET reste public.
const PROTECTED_METHODS = new Set(['POST', 'PUT', 'PATCH', 'DELETE']);

/**
 * Compare deux secrets en temps constant pour ne pas révéler, par la durée de réponse, combien de caractères sont corrects.
 * @param {string} provided Clé envoyée par le client.
 * @param {string} expected Clé configurée côté serveur.
 * @returns {boolean}
 */
function safeEqual(provided, expected) {
  const providedBuffer = Buffer.from(provided, 'utf8');
  const expectedBuffer = Buffer.from(expected, 'utf8');
  // timingSafeEqual lève une exception si les tailles diffèrent : on refuse avant de l'appeler.
  if (providedBuffer.length !== expectedBuffer.length) {
    return false;
  }
  return crypto.timingSafeEqual(providedBuffer, expectedBuffer);
}

/**
 * Crée le middleware de vérification de la clé API.
 * @param {string} [apiKey] Clé attendue ; vide ou absente = contrôle désactivé.
 * @returns {import('express').RequestHandler}
 */
function requireApiKey(apiKey) {
  return function apiKeyMiddleware(req, res, next) {
    if (!apiKey || !PROTECTED_METHODS.has(req.method)) {
      return next();
    }

    // Le schéma « Bearer » est insensible à la casse (RFC 7235) ; on récupère le jeton qui suit.
    const header = req.get('authorization') || '';
    const match = /^Bearer\s+(.+)$/i.exec(header);
    if (match && safeEqual(match[1].trim(), apiKey)) {
      return next();
    }

    res.set('WWW-Authenticate', 'Bearer');
    return res.status(401).json({ status: 401, message: 'Clé API manquante ou invalide' });
  };
}

module.exports = { requireApiKey, safeEqual };
