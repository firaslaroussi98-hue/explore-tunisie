# One image definition for every backend module:
#   docker build --build-arg MODULE=catalog-service backend
FROM maven:3.10-eclipse-temurin-25 AS build
ARG MODULE
WORKDIR /workspace
COPY . .
# Compose builds every module at once with the same cache: file locks keep the downloads apart.
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp -Daether.syncContext.named.factory=file-lock -Daether.syncContext.named.nameMapper=file-gav \
    -pl "services/${MODULE}" -am -DskipTests package \
    && cp services/${MODULE}/target/*-SNAPSHOT.jar /app.jar

FROM eclipse-temurin:25-jre
# Security fixes that are newer than the base image. Nothing here uses pebble, a program of that image with old libraries.
RUN apt-get update && apt-get upgrade -y && rm -rf /var/lib/apt/lists/* /usr/bin/pebble
RUN useradd -r -u 1001 etx
WORKDIR /app
COPY --from=build /app.jar app.jar
USER etx
# Without memory a service only looks alive: it ends, and Docker starts it again.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-jar", "app.jar"]
