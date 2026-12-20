// Routes CRUD /api/products : validation, appel du dépôt et codes HTTP du contrat commun.
const express = require('express');
const { validateProductInput } = require('../validation/productValidator');
const { ApiError } = require('../middleware/errorHandler');

/**
 * Convertit le paramètre :id en entier positif.
 * Un id non numérique ne peut désigner aucun produit : il donne donc 404 (et non 400).
 * @param {string} rawId
 * @returns {number|null} L'id, ou null s'il n'est pas un entier positif exploitable.
 */
function parseId(rawId) {
  if (!/^[1-9]\d*$/.test(rawId)) {
    return null;
  }
  const id = Number(rawId);
  return Number.isSafeInteger(id) ? id : null;
}

/** @param {string} rawId */
function productNotFound(rawId) {
  return new ApiError(404, `Produit introuvable (id : ${rawId})`);
}

/**
 * Valide le corps ou lève une ApiError 400 contenant le détail par champ.
 * @param {unknown} body
 */
function validateOrThrow(body) {
  const { errors, product } = validateProductInput(body);
  if (errors) {
    throw new ApiError(400, 'Données du produit invalides', errors);
  }
  return product;
}

/**
 * Crée le routeur des produits ; Express 5 transmet automatiquement les rejets de promesse au gestionnaire d'erreurs.
 * @param {{ findAll: Function, findById: Function, create: Function, update: Function, delete: Function }} repository
 * @returns {import('express').Router}
 */
function createProductRouter(repository) {
  const router = express.Router();

  // GET /api/products?name=... : filtre facultatif « contient », insensible à la casse.
  router.get('/', async (req, res) => {
    const name = typeof req.query.name === 'string' ? req.query.name.trim() : '';
    res.json(await repository.findAll({ name }));
  });

  router.get('/:id', async (req, res) => {
    const id = parseId(req.params.id);
    const product = id === null ? null : await repository.findById(id);
    if (!product) {
      throw productNotFound(req.params.id);
    }
    res.json(product);
  });

  // POST : 201 + en-tête Location pointant vers la nouvelle ressource.
  router.post('/', async (req, res) => {
    const data = validateOrThrow(req.body);
    const product = await repository.create(data);
    res.location(`${req.baseUrl}/${product.id}`).status(201).json(product);
  });

  // PUT : remplacement complet ; un id non numérique donne 404 avant même la validation du corps.
  router.put('/:id', async (req, res) => {
    const id = parseId(req.params.id);
    if (id === null) {
      throw productNotFound(req.params.id);
    }
    const data = validateOrThrow(req.body);
    const product = await repository.update(id, data);
    if (!product) {
      throw productNotFound(req.params.id);
    }
    res.json(product);
  });

  router.delete('/:id', async (req, res) => {
    const id = parseId(req.params.id);
    const deleted = id === null ? false : await repository.delete(id);
    if (!deleted) {
      throw productNotFound(req.params.id);
    }
    res.status(204).end();
  });

  return router;
}

module.exports = { createProductRouter, parseId };
