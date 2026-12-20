# Image Docker de l'API produits Spring Boot : build Maven multi-étapes puis exécution sur un JRE léger

# ── Étape 1 : compilation avec le JDK 21 et le wrapper Maven ──
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app

# Copie du wrapper et du pom seuls : la couche des dépendances reste en cache tant que le pom ne change pas
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline

# Copie des sources puis création du jar (les tests sont lancés à part avec "mvn test")
COPY src ./src
RUN ./mvnw -B package -DskipTests

# ── Étape 2 : image d'exécution, JRE seul (sans compilateur ni Maven) ──
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Utilisateur système sans privilèges : le processus Java ne tourne pas en root
RUN addgroup -S spring && adduser -S spring -G spring

# Seul le jar produit à l'étape 1 est conservé
COPY --from=build /app/target/product-api-spring.jar app.jar
USER spring:spring

# Port HTTP de Spring Boot (server.port)
EXPOSE 8080

# Docker marque le conteneur "healthy" quand l'actuator répond (wget est fourni par BusyBox dans Alpine)
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
    CMD wget -qO- http://localhost:8080/actuator/health || exit 1

# JAVA_TOOL_OPTIONS (ex. -Xmx256m) est lu automatiquement par la JVM si besoin
ENTRYPOINT ["java", "-jar", "app.jar"]
