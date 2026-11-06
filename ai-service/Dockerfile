# ── Stage 1: Build AI Service with Maven & Temurin JDK 21 ────────
FROM maven:3.9-eclipse-temurin-21-alpine AS builder
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests -B

# ── Stage 2: Minimal Production JRE Runtime ─────────────────────
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S mego && adduser -S mego -G mego && chown -R mego:mego /app
USER mego:mego

COPY --chown=mego:mego --from=builder /app/target/*.jar app.jar

EXPOSE 8082

ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
