# One image definition for every backend module:
#   docker build --build-arg MODULE=catalog-service backend
FROM maven:3.10-eclipse-temurin-25 AS build
ARG MODULE
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp -pl "services/${MODULE}" -am -DskipTests package \
    && cp services/${MODULE}/target/*-SNAPSHOT.jar /app.jar

FROM eclipse-temurin:25-jre
RUN useradd -r -u 1001 etx && command -v curl
WORKDIR /app
COPY --from=build /app.jar app.jar
USER etx
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
