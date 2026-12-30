# Website: built with Node, served by Caddy, which also forwards the API calls to the Gateway.
FROM node:22-alpine AS build
WORKDIR /build
COPY package.json package-lock.json ./
RUN --mount=type=cache,id=reverde-npm,target=/root/.npm npm ci --no-audit --no-fund
COPY . .
RUN npm run build:web

FROM caddy:2-alpine
COPY Caddyfile /etc/caddy/Caddyfile
COPY --from=build /build/dist/web.APP/browser /srv
EXPOSE 80
