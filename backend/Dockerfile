# ---- build stage ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---- runtime stage ----
FROM eclipse-temurin:21-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl mysql-client fontconfig \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system bc && useradd --system --gid bc --home /app bc \
    && mkdir -p /app/logs /backups /exports && chown -R bc:bc /app /backups /exports
WORKDIR /app
COPY --from=build /build/target/bc-manager.jar app.jar
USER bc
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -Duser.timezone=Asia/Kolkata -Djava.awt.headless=true" \
    SPRING_PROFILES_ACTIVE=prod \
    LOG_DIR=/app/logs
HEALTHCHECK --interval=20s --timeout=5s --start-period=60s --retries=5 \
    CMD curl -fsS http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
