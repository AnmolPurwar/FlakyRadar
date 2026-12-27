# FlakyRadar API image (used by Render, see render.yaml; verified in CI by the "api-image" job).
# Build from the REPO ROOT, because the API module needs the parent pom and the Maven wrapper:
#   docker build -f flakyradar-api/Dockerfile -t flakyradar-api .

# ---- Stage 1: build the jar with the project's own Maven wrapper (same Maven as local and CI) ----
FROM eclipse-temurin:21-jdk-noble AS build
WORKDIR /src

# Poms first: the dependency download layer is reused until a pom changes
COPY mvnw pom.xml ./
COPY .mvn .mvn
COPY flakyradar-client/pom.xml flakyradar-client/
COPY e2e-tests/pom.xml e2e-tests/
COPY flakyradar-api/pom.xml flakyradar-api/
RUN chmod +x mvnw && ./mvnw -B -q -pl flakyradar-api -am dependency:go-offline

COPY flakyradar-api/src flakyradar-api/src
# Tests already ran in CI (and need an embedded database), so the image build only packages
RUN ./mvnw -B -q -pl flakyradar-api -am package -DskipTests \
 && cp flakyradar-api/target/flakyradar-api-*.jar /src/application.jar \
 && java -Djarmode=tools -jar /src/application.jar extract --layers --destination /src/extracted

# ---- Stage 2: small runtime image (JRE only, no build tools, no source) ----
FROM eclipse-temurin:21-jre-noble
WORKDIR /app

# Never run as root
RUN useradd --system --uid 10001 --no-create-home flakyradar

# Spring Boot layers, least to most frequently changing: a code-only change rebuilds only the last layer
COPY --from=build /src/extracted/dependencies/ ./
COPY --from=build /src/extracted/spring-boot-loader/ ./
COPY --from=build /src/extracted/snapshot-dependencies/ ./
COPY --from=build /src/extracted/application/ ./

USER 10001

# Tuned for Render's free tier (512 MB RAM, 0.1 CPU), where startup time matters more than peak speed:
# - MaxRAMPercentage: heap sized from the container limit, leaving room for metaspace and threads
# - SerialGC: the lightest collector, best for one small CPU
# - TieredStopAtLevel=1: only the quick JIT compiler, so startup is much faster on a slow CPU
# Override any of it with the JAVA_TOOL_OPTIONS environment variable.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k"

# Documentation only: the real port comes from $PORT (Render sets it), default 8085
EXPOSE 8085
ENTRYPOINT ["java", "-jar", "application.jar"]
