# syntax=docker/dockerfile:1

# Estágio 1: build do jar (o Maven da imagem, não o mvnw — cache de camadas)
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q package -DskipTests

# Estágio 2: runtime enxuto, sem Maven nem fontes
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --uid 10001 --no-create-home spikescore
USER spikescore
COPY --from=build /app/target/*.jar app.jar
# QUEBRA PROPOSITAL (task 4.5): sobe na 9999, health check bate na 8080
ENV SERVER_PORT=9999
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
