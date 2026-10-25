# syntax=docker/dockerfile:1.7
# One Dockerfile for every service in the monorepo:
#   docker build --build-arg SERVICE=user-service -t ecom/user-service .
# Stage 1 builds only the requested module (+ the parent POM); Stage 2 is a small JRE image running as non-root.

FROM maven:3.9-eclipse-temurin-21 AS build
ARG SERVICE
WORKDIR /src
COPY pom.xml .
COPY services services
# BuildKit cache mount: Maven dependencies are downloaded once and reused across all six image builds.
RUN --mount=type=cache,target=/root/.m2 \
    test -n "$SERVICE" && \
    mvn -q -B -pl services/${SERVICE} -am package -DskipTests && \
    cp services/${SERVICE}/target/${SERVICE}-*-SNAPSHOT.jar /app.jar

FROM eclipse-temurin:21-jre
ARG SERVICE
LABEL org.opencontainers.image.title="ecom-${SERVICE}"
RUN groupadd --system app && useradd --system --gid app --home /app app
WORKDIR /app
COPY --from=build --chown=app:app /app.jar /app/app.jar
USER app
# Container-aware heap sizing; override with JAVA_OPTS.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
