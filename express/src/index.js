// Point d'entrée : lit l'environnement, se connecte à MySQL, prépare la table puis démarre le serveur HTTP.
const mysql = require('mysql2/promise');
const { createApp } = require('./app');
const { ensureSchema, seedDemoProducts } = require('./db/schema');
const { MysqlProductRepository } = require('./repositories/mysqlProductRepository');

/**
 * Lit la configuration depuis les variables d'environnement (valeurs par défaut adaptées au développement local).
 * @param {NodeJS.ProcessEnv} env
 */
function readConfig(env) {
  return {
    port: Number(env.PORT || 3000),
    apiKey: env.API_KEY || '',
    autoMigrate: env.DB_AUTO_MIGRATE !== 'false',
    seed: env.APP_SEED !== 'false',
    connectRetries: Number(env.DB_CONNECT_RETRIES || 15),
    connectDelayMs: Number(env.DB_CONNECT_DELAY_MS || 2000),
    db: {
      host: env.DB_HOST || 'localhost',
      port: Number(env.DB_PORT || 3306),
      user: env.DB_USER || 'root',
      password: env.DB_PASSWORD || '',
      database: env.DB_NAME || 'productdb',
      connectionLimit: Number(env.DB_POOL_SIZE || 10),
      waitForConnections: true,
    },
  };
}

/**
 * Attend que MySQL accepte les connexions : dans docker compose, la base peut encore être en cours de démarrage.
 * @param {import('mysql2/promise').Pool} pool
 * @param {number} retries Nombre maximal de tentatives.
 * @param {number} delayMs Pause entre deux tentatives.
 */
async function waitForDatabase(pool, retries, delayMs) {
  for (let attempt = 1; attempt <= retries; attempt++) {
    try {
      await pool.query('SELECT 1');
      return;
    } catch (error) {
      if (attempt === retries) {
        throw error;
      }
      console.warn(`MySQL indisponible (tentative ${attempt}/${retries}) : ${error.code || error.message}. Nouvel essai dans ${delayMs} ms…`);
      await new Promise((resolve) => setTimeout(resolve, delayMs));
    }
  }
}

/** Démarre l'API ; quitte le processus avec le code 1 si la base reste injoignable. */
async function main() {
  const config = readConfig(process.env);
  const pool = mysql.createPool(config.db);

  await waitForDatabase(pool, config.connectRetries, config.connectDelayMs);
  if (config.autoMigrate) {
    await ensureSchema(pool);
  }
  if (config.seed) {
    const inserted = await seedDemoProducts(pool);
    if (inserted > 0) {
      console.log(`${inserted} produits de démonstration insérés`);
    }
  }

  const app = createApp({ repository: new MysqlProductRepository(pool), apiKey: config.apiKey });
  const server = app.listen(config.port, () => {
    console.log(`Product API Express démarrée sur le port ${config.port} (Swagger UI : /api-docs)`);
    if (!config.apiKey) {
      console.warn('API_KEY vide : les écritures ne sont pas protégées');
    }
  });

  // Arrêt propre sur `docker stop` (SIGTERM) ou Ctrl+C : on termine les requêtes puis on ferme le pool.
  const shutdown = (signal) => {
    console.log(`${signal} reçu, arrêt du serveur…`);
    server.close(() => {
      pool.end().finally(() => process.exit(0));
    });
  };
  process.on('SIGTERM', shutdown);
  process.on('SIGINT', shutdown);
}

main().catch((error) => {
  console.error('Échec du démarrage :', error.message);
  process.exit(1);
});
