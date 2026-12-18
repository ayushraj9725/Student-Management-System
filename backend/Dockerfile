# ===================================================================
# Multi-Stage Dockerfile for MySchool Care Spring Boot Backend (Java 21)
# Compatible with Render, Docker Compose, and AWS ECS Fargate
# ===================================================================

FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app

# Copy Maven wrapper and pom first for layer caching
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && (./mvnw dependency:go-offline -B || true)

# Copy source and build executable JAR (tests run in CI prior to image build)
COPY src src
RUN ./mvnw clean package -DskipTests -B

# -------------------------------------------------------------------
# Production Runtime Stage (Minimal JRE, Non-Root User)
# -------------------------------------------------------------------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup \
    && apk add --no-cache curl

COPY --from=builder /app/target/*.jar app.jar
RUN chown appuser:appgroup app.jar

USER appuser

ENV PORT=8085
EXPOSE 8085

HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
  CMD curl -fsS http://localhost:${PORT}/actuator/health/readiness || exit 1

ENTRYPOINT ["sh", "-c", "java -XX:MaxRAMPercentage=75.0 -Djava.security.egd=file:/dev/./urandom -Dserver.port=${PORT} -jar app.jar"]
