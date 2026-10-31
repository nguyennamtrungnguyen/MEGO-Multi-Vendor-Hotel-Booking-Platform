# ── Stage 1: Build Application with Maven & Temurin JDK 21 ───────
FROM maven:3.9-eclipse-temurin-21-alpine AS builder
WORKDIR /app

# Cache dependencies
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy source code and package JAR
COPY src ./src
RUN mvn clean package -DskipTests -B

# ── Stage 2: Minimal Production JRE Runtime ─────────────────────
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Tạo non-root user vì an toàn bảo mật
RUN addgroup -S mego && adduser -S mego -G mego
USER mego:mego

# Copy JAR từ stage build
COPY --from=builder /app/target/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]

