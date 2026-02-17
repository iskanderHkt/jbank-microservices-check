FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Добавляем wait-for-it для ожидания БД
RUN apk add --no-cache bash curl

COPY target/user-service-0.0.1-SNAPSHOT.jar app.jar

# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD curl -f http://localhost:8081/actuator/health || exit 1

EXPOSE 8081

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]