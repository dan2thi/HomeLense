FROM node:24-alpine AS ui
WORKDIR /build/frontend
COPY frontend/package*.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS api
WORKDIR /build/backend
COPY backend/ ./
COPY --from=ui /build/frontend/dist /build/frontend/dist
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre AS runtime
ARG BUILD_VERSION=dev
LABEL io.hass.type="app" \
      io.hass.version="${BUILD_VERSION}" \
      org.opencontainers.image.source="https://github.com/dan2thi/HomeLense"
WORKDIR /opt/homelense
COPY --from=api /build/backend/target/homelense.jar ./homelense.jar
# Home Assistant writes the app's JSON options at startup. JSON is a YAML subset.
ENV SERVER_ADDRESS=0.0.0.0 HOMELENSE_PEER=172.30.32.2 SPRING_PROFILES_ACTIVE=mariadb \
    SPRING_CONFIG_IMPORT="optional:file:/data/options.json[.yaml]"
ENTRYPOINT ["java","-XX:MaxRAMPercentage=55","-XX:+UseSerialGC","-jar","homelense.jar"]

# Supervisor and Docker use different names for ARM64.
FROM runtime AS runtime-amd64
LABEL io.hass.arch="amd64"

FROM runtime AS runtime-arm64
LABEL io.hass.arch="aarch64"

FROM runtime-${TARGETARCH}
