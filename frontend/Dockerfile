# One file for both sites: --target web or --target backoffice.
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
COPY traveler-web/package.json traveler-web/
COPY backoffice/package.json backoffice/
COPY provider-portal/package.json provider-portal/
COPY admin-portal/package.json admin-portal/
RUN npm ci
COPY . .
RUN npm run build

FROM node:24-alpine AS web-dependencies
WORKDIR /app
COPY package.json package-lock.json ./
COPY traveler-web/package.json traveler-web/
COPY backoffice/package.json backoffice/
COPY provider-portal/package.json provider-portal/
COPY admin-portal/package.json admin-portal/
RUN npm ci --omit=dev -w traveler-web

FROM node:24-alpine AS web
WORKDIR /app/traveler-web
ENV NODE_ENV=production PORT=3000
COPY --from=web-dependencies /app/node_modules /app/node_modules
COPY traveler-web/package.json ./
COPY --from=build /app/traveler-web/build ./build
USER node
EXPOSE 3000
CMD ["node", "/app/node_modules/@react-router/serve/bin.cjs", "./build/server/index.js"]

FROM nginxinc/nginx-unprivileged:1.29-alpine AS backoffice
COPY backoffice.nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/backoffice/dist /usr/share/nginx/html/backoffice
EXPOSE 8080
