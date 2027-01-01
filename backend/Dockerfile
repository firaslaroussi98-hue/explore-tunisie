# One image definition for every backend module:
#   docker build --build-arg MODULE=catalog-service backend
# This part is the same for every image, so Docker does it once: eight Mavens at a time were refused by the library server (HTTP 429).
FROM maven:3.10-eclipse-temurin-25 AS build
WORKDIR /workspace
COPY . .
# That server also counts strangers on the same address. Ten tries, each waiting five seconds longer than the last.
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp -Daether.transport.http.retryHandler.count=10 -DskipTests package \
    && mkdir /apps && for jar in services/*/target/*-SNAPSHOT.jar; do cp "$jar" "/apps/$(echo "$jar" | cut -d/ -f2).jar"; done

FROM eclipse-temurin:25-jre
# Security fixes that are newer than the base image. Nothing here uses pebble, a program of that image with old libraries.
RUN apt-get update && apt-get upgrade -y && rm -rf /var/lib/apt/lists/* /usr/bin/pebble
RUN useradd -r -u 1001 etx
WORKDIR /app
ARG MODULE
COPY --from=build /apps/${MODULE}.jar app.jar
USER etx
# Without memory a service only looks alive: it ends, and Docker starts it again.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-jar", "app.jar"]
