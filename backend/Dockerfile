# ── Build Stage ──────────────────────────────────────────────────────
FROM maven:3.9.6-eclipse-temurin-17 AS builder
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline -B -q

COPY src ./src
RUN mvn package -DskipTests -B -q

# ── Runtime Stage ─────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN addgroup -S finverse && adduser -S finverse -G finverse

COPY --from=builder /app/target/*.jar app.jar

RUN mkdir -p /app/uploads && chown -R finverse:finverse /app

USER finverse

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
