# syntax=docker/dockerfile:1
# 1-bosqich: loyihani yig'ish (kompyuterda Maven o'rnatilishi shart emas)
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Internet uzilib qolsa, Maven qayta urinadi (har fayl uchun 10 marta)
ENV MAVEN_ARGS="-B -q -Daether.connector.http.retryHandler.count=10 -Daether.connector.http.retryHandler.requestSentEnabled=true -Daether.connector.connectTimeout=30000 -Daether.connector.requestTimeout=120000"

# Yuklangan kutubxonalar Docker keshida (~/.m2) saqlanadi: build yiqilsa ham keyingi urinish
# boshidan emas, to'xtagan joyidan davom etadi. Butun buyruq ham 3 martagacha takrorlanadi.
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 \
    for i in 1 2 3; do mvn dependency:go-offline && break; echo "Qayta urinish ($i)..."; sleep 5; done
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    for i in 1 2 3; do mvn package -DskipTests && exit 0; echo "Qayta urinish ($i)..."; sleep 5; done; exit 1

# 2-bosqich: faqat tayyor jar bilan yengil image
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app && mkdir -p /app/files && chown app:app /app/files
USER app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
