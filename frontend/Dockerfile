FROM node:24-alpine AS build
WORKDIR /build
ENV NUXT_TELEMETRY_DISABLED=1
COPY package.json package-lock.json .npmrc ./
# postinstall (nuxt prepare) needs the sources; the build does that step anyway.
RUN npm ci --ignore-scripts --no-audit --no-fund
COPY . .
RUN npm run build

FROM node:24-alpine
WORKDIR /app
ENV NODE_ENV=production HOST=0.0.0.0 PORT=3000
COPY --from=build /build/.output ./
USER node
EXPOSE 3000
HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --start-interval=2s --retries=3 \
    CMD ["wget", "-q", "-O", "/dev/null", "http://127.0.0.1:3000/healthz"]
CMD ["node", "server/index.mjs"]
