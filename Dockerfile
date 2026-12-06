# One image that holds both parts: the React app is built first and then
# served by Spring Boot, so the whole tracker runs as a single web service.

# 1) Build the React frontend
FROM node:20-alpine AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

# 2) Build the Spring Boot backend, with the React files inside it
FROM maven:3.9-eclipse-temurin-17 AS api
WORKDIR /app
COPY backend/pom.xml ./
RUN mvn -B -q dependency:go-offline || true
COPY backend/src ./src
COPY --from=web /web/dist ./src/main/resources/static
RUN mvn -B -q -DskipTests package

# 3) Small runtime image
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 10001 tracker
COPY --from=api /app/target/*.jar app.jar
USER tracker
# Settings that suit a small free server (512 MB of memory)
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
