# Image Docker de production de l'API Express (LAB 11, étape 17) : build multi-étapes sur node:20-alpine.

# ── Étape 1 : dépendances de production uniquement ─────────────────────
# Le Dockerfile de l'énoncé lance « npm run build » : inutile ici, le projet est en JavaScript
# CommonJS exécuté tel quel par Node (pas de TypeScript ni de bundler, donc rien à compiler).
FROM node:20-alpine AS deps
WORKDIR /app
# Copier d'abord les manifestes permet à Docker de réutiliser le cache tant qu'ils ne changent pas.
COPY package.json package-lock.json ./
RUN npm ci --omit=dev

# ── Étape 2 : image d'exécution minimale ───────────────────────────────
FROM node:20-alpine AS runtime
WORKDIR /app
ENV NODE_ENV=production \
    PORT=3000

# Seuls les fichiers nécessaires à l'exécution sont copiés (pas de tests, pas de mocha/supertest).
COPY --from=deps --chown=node:node /app/node_modules ./node_modules
COPY --chown=node:node package.json ./
COPY --chown=node:node src ./src
COPY --chown=node:node docs ./docs

# L'utilisateur non-root « node » est fourni par l'image officielle : limite l'impact d'une faille.
USER node

EXPOSE 3000

# wget est inclus dans Alpine (BusyBox) : pas besoin d'installer curl pour la sonde de santé.
HEALTHCHECK --interval=15s --timeout=3s --start-period=30s --retries=3 \
  CMD wget -qO- http://localhost:3000/health || exit 1

# Lancement direct par node (sans npm) pour que SIGTERM atteigne le processus et déclenche l'arrêt propre.
CMD ["node", "src/index.js"]
