// Fabrique de l'application Express : aucune connexion à la base ici, le dépôt est injecté (MySQL ou mémoire).
const fs = require('node:fs');
const path = require('node:path');
const express = require('express');
const yaml = require('js-yaml');
const swaggerUi = require('swagger-ui-express');
const { createProductRouter } = require('./routes/products');
const { requireApiKey } = require('./middleware/apiKey');
const { notFoundHandler, errorHandler } = require('./middleware/errorHandler');

const OPENAPI_PATH = path.join(__dirname, '..', 'docs', 'express-openapi.yaml');

/**
 * Lit la spécification OpenAPI écrite à la main (YAML) et la convertit en objet JavaScript.
 * @returns {object}
 */
function loadOpenApiSpec() {
  return yaml.load(fs.readFileSync(OPENAPI_PATH, 'utf8'));
}

/**
 * Construit l'application Express complète.
 * @param {{ repository: object, apiKey?: string }} options
 *   `repository` : dépôt de produits (MysqlProductRepository ou MemoryProductRepository) ;
 *   `apiKey` : clé exigée sur les écritures, vide = API ouverte.
 * @returns {import('express').Express}
 */
function createApp({ repository, apiKey = '' } = {}) {
  if (!repository) {
    throw new Error('createApp : un dépôt de produits (repository) est obligatoire');
  }

  const app = express();
  app.disable('x-powered-by');
  app.use(express.json());

  // Sonde de vie utilisée par le HEALTHCHECK Docker.
  app.get('/health', (req, res) => {
    res.json({ status: 'UP' });
  });

  // Documentation : Swagger UI interactive et spécification brute pour Postman / outils externes.
  const openApiSpec = loadOpenApiSpec();
  app.get('/api-docs.json', (req, res) => {
    res.json(openApiSpec);
  });
  app.use('/api-docs', swaggerUi.serve, swaggerUi.setup(openApiSpec, { customSiteTitle: 'Product API – Express' }));

  // La clé API est vérifiée avant les routes pour que toute écriture sous /api soit protégée.
  app.use('/api', requireApiKey(apiKey));
  app.use('/api/products', createProductRouter(repository));

  // Doivent rester en dernier : 404 JSON pour les routes inconnues, puis conversion des erreurs.
  app.use(notFoundHandler);
  app.use(errorHandler);

  return app;
}

module.exports = { createApp, loadOpenApiSpec };
