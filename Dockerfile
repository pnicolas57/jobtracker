# =====================================================================
# Image de l'application Job Tracker (interface Angular + API Spring Boot)
# Construction en 3 étapes ; toutes les images de base existent en ARM64 (NAS, VM) et x86.
#   docker build -t jobtracker:latest .
# =====================================================================

# ---- 1. Interface Angular -------------------------------------------
FROM node:24-alpine AS frontend
WORKDIR /build/frontend
COPY frontend/package*.json ./
RUN npm install --no-audit --no-fund
COPY frontend/ ./
RUN npx ng build --configuration production

# ---- 2. API Spring Boot (le build Angular est embarqué dans le jar) ---
FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /build/backend
COPY backend/pom.xml ./
RUN mvn -B -q dependency:go-offline
COPY backend/src ./src
COPY --from=frontend /build/frontend/dist/frontend/browser/ ./src/main/resources/static/
RUN mvn -B -q -DskipTests package && cp target/jobtracker-*.jar /build/app.jar

# ---- 3. Image d'exécution (JRE seul) ---------------------------------
FROM eclipse-temurin:21-jre
RUN groupadd --system app && useradd --system --gid app --home /app app
WORKDIR /app
COPY --from=backend /build/app.jar app.jar
USER app
ENV SPRING_PROFILES_ACTIVE=prod \
    TZ=Europe/Paris \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
