# One Dockerfile for all services:  docker build --build-arg SERVICE=bin-service -t reucle/bin-service:v1 .
FROM eclipse-temurin:17-jdk AS build
ARG SERVICE
WORKDIR /src
COPY services/${SERVICE}/src/main/java app/
COPY runtime/ runtime/
RUN if [ -d runtime/${SERVICE} ]; then MAIN=runtime/${SERVICE}; else MAIN=runtime/default; fi; \
    javac -encoding UTF-8 -d /out $(find app runtime/common $MAIN -name '*.java')

FROM eclipse-temurin:17-jre
ARG SERVICE
ARG VERSION=v1
ENV SERVICE_NAME=${SERVICE} APP_VERSION=${VERSION} PORT=8080
COPY --from=build /out /app
USER 10001
EXPOSE 8080
CMD ["java", "-XX:+UseSerialGC", "-Xmx64m", "-cp", "/app", "App"]
