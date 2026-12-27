# One file for both sites: --target web or --target backoffice.
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
COPY traveler-web/package.json traveler-web/
COPY backoffice/package.json backoffice/
RUN npm ci
COPY . .
RUN npm run build

FROM node:24-alpine AS web-dependencies
WORKDIR /app
COPY package.json package-lock.json ./
COPY traveler-web/package.json traveler-web/
COPY backoffice/package.json backoffice/
RUN npm ci --omit=dev -w traveler-web

FROM node:24-alpine AS web
# Security fixes that are newer than the base image. The running site needs no npm, which brings libraries of its own.
RUN apk upgrade --no-cache && rm -rf /usr/local/lib/node_modules /usr/local/bin/npm /usr/local/bin/npx /usr/local/bin/corepack /opt/yarn* /usr/local/bin/yarn*
WORKDIR /app/traveler-web
ENV NODE_ENV=production PORT=3000
COPY --from=web-dependencies /app/node_modules /app/node_modules
COPY traveler-web/package.json traveler-web/server.mjs ./
COPY --from=build /app/traveler-web/build ./build
USER node
EXPOSE 3000
CMD ["node", "server.mjs"]

FROM nginxinc/nginx-unprivileged:1.29-alpine AS backoffice
USER root
RUN apk upgrade --no-cache
USER 101
COPY backoffice.nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/backoffice/dist /usr/share/nginx/html/backoffice
EXPOSE 8080
