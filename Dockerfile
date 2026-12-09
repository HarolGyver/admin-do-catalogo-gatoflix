# syntax=docker/dockerfile:1

FROM eclipse-temurin:27-jdk AS builder

WORKDIR /workspace

COPY gradlew settings.gradle build.gradle gradle.properties ./
COPY gradle ./gradle
COPY build-logic ./build-logic
COPY domain/build.gradle ./domain/
COPY application/build.gradle ./application/
COPY infrastructure/build.gradle ./infrastructure/

RUN chmod +x ./gradlew

COPY domain/src ./domain/src
COPY application/src ./application/src
COPY infrastructure/src ./infrastructure/src

RUN ./gradlew :infrastructure:bootJar --no-daemon

FROM eclipse-temurin:27-jre AS runtime

WORKDIR /app

RUN groupadd --system appgroup && useradd --system --gid appgroup appuser \
    && mkdir -p /var/log/gatoflix \
    && chown -R appuser:appgroup /var/log/gatoflix \
    && chmod 755 /var/log/gatoflix

COPY --from=builder --chown=appuser:appgroup /workspace/build/libs/application.jar /app/application.jar

USER appuser

ENV SERVER_PORT=8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -Djava.net.preferIPv4Stack=true"

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/application.jar"]
