// Gestion centralisée des erreurs : toutes les réponses d'erreur ont la forme { status, message[, errors] }.

/** Erreur HTTP « métier » levée par les routes et convertie en JSON par errorHandler. */
class ApiError extends Error {
  /**
   * @param {number} status Code HTTP à renvoyer (4xx).
   * @param {string} message Message lisible en français.
   * @param {Record<string, string>} [errors] Détail des erreurs de validation par champ.
   */
  constructor(status, message, errors) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.errors = errors;
  }
}

/**
 * Répond 404 en JSON pour toute route non déclarée (à monter après toutes les routes).
 * @param {import('express').Request} req
 * @param {import('express').Response} res
 */
function notFoundHandler(req, res) {
  res.status(404).json({ status: 404, message: `Route introuvable : ${req.method} ${req.path}` });
}

/**
 * Middleware d'erreur Express (4 arguments) : traduit chaque erreur en réponse JSON sans trace de pile.
 * @param {Error & { status?: number, type?: string, errors?: Record<string, string> }} err
 * @param {import('express').Request} req
 * @param {import('express').Response} res
 * @param {import('express').NextFunction} next
 */
function errorHandler(err, req, res, next) {
  // Si la réponse est déjà partiellement envoyée, seul Express peut encore couper la connexion proprement.
  if (res.headersSent) {
    return next(err);
  }

  if (err instanceof ApiError) {
    const body = { status: err.status, message: err.message };
    if (err.errors) {
      body.errors = err.errors;
    }
    return res.status(err.status).json(body);
  }

  // Erreurs levées par express.json() (body-parser) : JSON mal formé, corps trop gros, encodage inconnu.
  if (err.type === 'entity.parse.failed') {
    return res.status(400).json({ status: 400, message: 'Corps de requête invalide : JSON mal formé' });
  }
  if (err.type === 'entity.too.large') {
    return res.status(413).json({ status: 413, message: 'Corps de requête trop volumineux' });
  }
  if (Number.isInteger(err.status) && err.status >= 400 && err.status < 500) {
    return res.status(err.status).json({ status: err.status, message: 'Requête invalide' });
  }

  // Erreur inattendue (MySQL indisponible, bug…) : on la journalise côté serveur mais on ne l'expose pas.
  console.error('[erreur]', err);
  return res.status(500).json({ status: 500, message: 'Erreur interne du serveur' });
}

module.exports = { ApiError, notFoundHandler, errorHandler };
