# 1) Build the Vue frontend.
FROM node:24-alpine AS frontend-build
WORKDIR /build/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2) Build the Spring Boot jar and embed the frontend (with-frontend profile).
FROM maven:3.9-eclipse-temurin-17 AS backend-build
WORKDIR /build
COPY backend/ ./backend/
COPY --from=frontend-build /build/frontend/dist ./frontend/dist
RUN mvn -B -f backend/pom.xml -DskipTests clean package -Pwith-frontend

# 3) Runtime: one JRE process serving the UI and the API.
FROM eclipse-temurin:17-jre-alpine AS runtime
RUN apk add --no-cache curl \
    && addgroup -S offerflow \
    && adduser -S offerflow -G offerflow \
    && mkdir -p /app/data \
    && chown -R offerflow:offerflow /app

WORKDIR /app
COPY --from=backend-build /build/backend/target/offerflow-api-*.jar /app/offerflow.jar

USER offerflow
EXPOSE 8080
ENV JAVA_OPTS=""
HEALTHCHECK --interval=30s --timeout=3s --start-period=45s --retries=5 \
    CMD curl -fsS http://127.0.0.1:8080/api/health || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/offerflow.jar"]
