// Tests d'intégration HTTP (Mocha + Supertest) sur createApp() avec le dépôt en mémoire : aucune base MySQL requise.
const assert = require('node:assert/strict');
const request = require('supertest');
const { createApp } = require('../src/app');
const { MemoryProductRepository } = require('../src/repositories/memoryProductRepository');
const { DEMO_PRODUCTS } = require('../src/db/schema');

const API_KEY = 'cle-de-test';
const AUTH = `Bearer ${API_KEY}`;

describe('Product API Express', () => {
  let app;

  // Application neuve avant chaque test : les tests restent indépendants les uns des autres.
  beforeEach(() => {
    app = createApp({ repository: new MemoryProductRepository(DEMO_PRODUCTS), apiKey: API_KEY });
  });

  describe('GET /api/products', () => {
    it('renvoie 200 et une liste non vide triée par id', async () => {
      const res = await request(app).get('/api/products').expect(200).expect('Content-Type', /json/);
      assert.ok(Array.isArray(res.body));
      assert.ok(res.body.length > 0, 'la liste ne doit pas être vide');
      assert.deepEqual(res.body.map((p) => p.id), [1, 2, 3, 4]);
    });

    it('expose id/price en nombres et aucun horodatage', async () => {
      const res = await request(app).get('/api/products').expect(200);
      const [first] = res.body;
      assert.deepEqual(Object.keys(first).sort(), ['description', 'id', 'name', 'price', 'quantity']);
      assert.equal(typeof first.id, 'number');
      assert.equal(typeof first.price, 'number');
    });

    it('filtre par nom sans tenir compte de la casse', async () => {
      const res = await request(app).get('/api/products').query({ name: 'SAMSUNG' }).expect(200);
      assert.equal(res.body.length, 1);
      assert.equal(res.body[0].name, 'Samsung Galaxy S24');
    });

    it('renvoie une liste vide si aucun nom ne correspond', async () => {
      const res = await request(app).get('/api/products?name=inexistant').expect(200);
      assert.deepEqual(res.body, []);
    });
  });

  describe('GET /api/products/:id', () => {
    it('renvoie 200 et le produit demandé', async () => {
      const res = await request(app).get('/api/products/2').expect(200);
      assert.equal(res.body.name, 'Samsung Galaxy S24');
      assert.equal(res.body.price, 9800);
    });

    it('renvoie 404 avec un message JSON pour un id inconnu', async () => {
      const res = await request(app).get('/api/products/999').expect(404);
      assert.equal(res.body.status, 404);
      assert.match(res.body.message, /introuvable/);
    });

    it('renvoie 404 pour un id non numérique', async () => {
      await request(app).get('/api/products/abc').expect(404);
    });
  });

  describe('POST /api/products', () => {
    it('crée un produit : 201, corps complet et en-tête Location', async () => {
      const res = await request(app)
        .post('/api/products')
        .set('Authorization', AUTH)
        .send({ name: 'Souris Logitech', description: null, price: 79.99, quantity: 5 })
        .expect(201);
      assert.deepEqual(res.body, { id: 5, name: 'Souris Logitech', description: null, price: 79.99, quantity: 5 });
      assert.equal(res.headers.location, '/api/products/5');
    });

    it('applique quantity = 0 et description = null par défaut', async () => {
      const res = await request(app).post('/api/products').set('Authorization', AUTH).send({ name: 'Tapis', price: 10 }).expect(201);
      assert.equal(res.body.quantity, 0);
      assert.equal(res.body.description, null);
    });

    it('refuse un produit sans nom (400 + errors.name)', async () => {
      const res = await request(app).post('/api/products').set('Authorization', AUTH).send({ price: 10 }).expect(400);
      assert.equal(res.body.status, 400);
      assert.ok(res.body.errors.name);
    });

    it('refuse un nom composé uniquement d\'espaces', async () => {
      const res = await request(app).post('/api/products').set('Authorization', AUTH).send({ name: '   ', price: 10 }).expect(400);
      assert.ok(res.body.errors.name);
    });

    it('refuse un prix négatif', async () => {
      const res = await request(app).post('/api/products').set('Authorization', AUTH).send({ name: 'X', price: -1 }).expect(400);
      assert.ok(res.body.errors.price);
    });

    it('refuse un prix envoyé sous forme de chaîne', async () => {
      const res = await request(app).post('/api/products').set('Authorization', AUTH).send({ name: 'X', price: '10' }).expect(400);
      assert.ok(res.body.errors.price);
    });

    it('refuse une quantité non entière', async () => {
      const res = await request(app).post('/api/products').set('Authorization', AUTH).send({ name: 'X', price: 1, quantity: 1.5 }).expect(400);
      assert.ok(res.body.errors.quantity);
    });

    it('renvoie 400 pour un JSON mal formé', async () => {
      const res = await request(app)
        .post('/api/products')
        .set('Authorization', AUTH)
        .set('Content-Type', 'application/json')
        .send('{"name": "X", "price": ')
        .expect(400);
      assert.equal(res.body.status, 400);
      assert.match(res.body.message, /JSON/);
    });
  });

  describe('PUT /api/products/:id', () => {
    it('remplace le produit et renvoie 200', async () => {
      const res = await request(app)
        .put('/api/products/1')
        .set('Authorization', AUTH)
        .send({ name: 'Lenovo ThinkPad', price: 9000.5, quantity: 3 })
        .expect(200);
      assert.deepEqual(res.body, { id: 1, name: 'Lenovo ThinkPad', description: null, price: 9000.5, quantity: 3 });

      const check = await request(app).get('/api/products/1').expect(200);
      assert.equal(check.body.name, 'Lenovo ThinkPad');
    });

    it('renvoie 404 pour un produit inexistant', async () => {
      await request(app).put('/api/products/999').set('Authorization', AUTH).send({ name: 'X', price: 1 }).expect(404);
    });

    it('renvoie 400 si le corps est invalide', async () => {
      const res = await request(app).put('/api/products/1').set('Authorization', AUTH).send({ name: '', price: -5 }).expect(400);
      assert.ok(res.body.errors.name);
      assert.ok(res.body.errors.price);
    });
  });

  describe('DELETE /api/products/:id', () => {
    it('supprime le produit (204) puis il devient introuvable (404)', async () => {
      await request(app).delete('/api/products/3').set('Authorization', AUTH).expect(204);
      await request(app).get('/api/products/3').expect(404);
    });

    it('renvoie 404 pour un produit inexistant', async () => {
      await request(app).delete('/api/products/999').set('Authorization', AUTH).expect(404);
    });
  });

  describe('Sécurité par clé API', () => {
    it('renvoie 401 sans en-tête Authorization', async () => {
      const res = await request(app).post('/api/products').send({ name: 'X', price: 1 }).expect(401);
      assert.deepEqual(res.body, { status: 401, message: 'Clé API manquante ou invalide' });
    });

    it('renvoie 401 avec une clé incorrecte', async () => {
      await request(app).delete('/api/products/1').set('Authorization', 'Bearer mauvaise-cle').expect(401);
      await request(app).get('/api/products/1').expect(200);
    });

    it('laisse les lectures (GET) publiques', async () => {
      await request(app).get('/api/products').expect(200);
    });

    it('n\'exige aucune clé quand API_KEY est vide', async () => {
      const openApp = createApp({ repository: new MemoryProductRepository(), apiKey: '' });
      await request(openApp).post('/api/products').send({ name: 'Libre', price: 1 }).expect(201);
    });
  });

  describe('Routes techniques', () => {
    it('GET /health renvoie {"status":"UP"}', async () => {
      const res = await request(app).get('/health').expect(200);
      assert.deepEqual(res.body, { status: 'UP' });
    });

    it('GET /api-docs.json renvoie la spécification OpenAPI', async () => {
      const res = await request(app).get('/api-docs.json').expect(200);
      assert.match(res.body.openapi, /^3\.0/);
      assert.equal(res.body.info.title, 'Product API – Express');
      assert.ok(res.body.paths['/api/products/{id}']);
    });

    it('GET /api-docs/ sert la page Swagger UI', async () => {
      const res = await request(app).get('/api-docs/').expect(200);
      assert.match(res.text, /swagger-ui/i);
    });

    it('renvoie 404 JSON pour une route inconnue', async () => {
      const res = await request(app).get('/route/inconnue').expect(404);
      assert.equal(res.body.status, 404);
      assert.ok(res.body.message);
    });

    it('renvoie 500 JSON sans trace de pile si le dépôt échoue', async () => {
      // Dépôt factice qui simule une panne MySQL ; console.error est neutralisé pour garder une sortie lisible.
      const brokenRepository = { findAll: async () => { throw new Error('connexion perdue'); } };
      const brokenApp = createApp({ repository: brokenRepository });
      const originalConsoleError = console.error;
      console.error = () => {};
      try {
        const res = await request(brokenApp).get('/api/products').expect(500);
        assert.deepEqual(res.body, { status: 500, message: 'Erreur interne du serveur' });
      } finally {
        console.error = originalConsoleError;
      }
    });
  });
});
