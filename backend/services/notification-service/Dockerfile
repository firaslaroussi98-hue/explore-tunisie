# Build context is backend/ (see ../infra/docker-compose/docker-compose.yml).
# Multi-stage build: compile with Maven, run on a slim JRE.

FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml ./
COPY libs ./libs
COPY services ./services
RUN mvn -B -ntp -pl services/notification-service -am -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd -r -u 1001 etx
COPY --from=build /workspace/services/notification-service/target/*.jar app.jar
USER etx
EXPOSE 8087
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
