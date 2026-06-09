FROM maven:3.9.11-eclipse-temurin-25 AS build

WORKDIR /workspace
COPY pom.xml .
RUN set -eux; \
    for attempt in 1 2 3 4 5; do \
        mvn -q -DskipTests -Dmaven.wagon.http.retryHandler.count=5 dependency:go-offline && break; \
        if [ "$attempt" = "5" ]; then exit 1; fi; \
        sleep 5; \
    done
COPY src ./src
RUN set -eux; \
    for attempt in 1 2 3 4 5; do \
        mvn -q -Dmaven.wagon.http.retryHandler.count=5 test package && break; \
        if [ "$attempt" = "5" ]; then exit 1; fi; \
        sleep 5; \
    done

FROM eclipse-temurin:25-jre

RUN set -eux; \
    for attempt in 1 2 3 4 5; do \
        apt-get update \
            && apt-get install -y --no-install-recommends -o Acquire::Retries=5 ffmpeg \
            && break; \
        if [ "$attempt" = "5" ]; then exit 1; fi; \
        sleep 5; \
    done; \
    rm -rf /var/lib/apt/lists/*

WORKDIR /app
RUN mkdir -p /data/compressions
COPY --from=build /workspace/target/compression-api-0.1.0.jar /app/app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-Dreactor.schedulers.defaultBoundedElasticOnVirtualThreads=true", "-jar", "/app/app.jar"]
