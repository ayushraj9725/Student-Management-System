# ===================================================================
# Multi-Stage Dockerfile for MySchool Care Spring Boot Backend (Java 21)
# Compatible with Render, Docker Compose, and AWS ECS Fargate
# ===================================================================

FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /app

# Use GCS Maven Central mirror to avoid 429 rate limits on shared CI runners
RUN mkdir -p /root/.m2 && printf '<settings><mirrors><mirror><id>google-maven-central</id><url>https://maven-central.storage-download.googleapis.com/maven2</url><mirrorOf>central</mirrorOf></mirror></mirrors></settings>\n' > /root/.m2/settings.xml

# Copy pom first for dependency layer caching (Maven 3.9.9 is pre-installed)
COPY pom.xml ./
RUN mvn dependency:go-offline -B || true

# Copy source and build executable JAR (tests run in CI prior to image build)
COPY src src
RUN mvn clean package -DskipTests -B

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
