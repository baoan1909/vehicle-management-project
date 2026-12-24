# Pin the Alpine family so Trivy results stay reproducible between CI runs.
FROM eclipse-temurin:21-jdk-alpine-3.24 AS build

WORKDIR /workspace

COPY .mvn .mvn
COPY mvnw pom.xml ./

RUN --mount=type=cache,target=/root/.m2 \
    chmod +x mvnw && MVNW_REPOURL=https://maven-central.storage-download.googleapis.com/maven2 \
    ./mvnw -B -ntp -s .mvn/ci-settings.xml -Daether.connector.basic.threads=4 -DskipTests dependency:go-offline

COPY src src

RUN --mount=type=cache,target=/root/.m2 \
    MVNW_REPOURL=https://maven-central.storage-download.googleapis.com/maven2 \
    ./mvnw -B -ntp -s .mvn/ci-settings.xml -Daether.connector.basic.threads=4 -DskipTests package \
    && JAR_FILE="$(find target -maxdepth 1 -type f -name '*.jar' ! -name '*.original' -print -quit)" \
    && cp "$JAR_FILE" /workspace/app.jar

FROM eclipse-temurin:21-jre-alpine-3.24

WORKDIR /app

# The base image can retain an older Alpine package set. Upgrade it during the
# image build so the runtime includes the patched libexpat package (CVE-2026-77214)
# detected by the container security gate.
RUN apk upgrade --no-cache \
    && apk add --no-cache wget 'busybox>=1.37.0-r34' 'busybox-binsh>=1.37.0-r34' 'ssl_client>=1.37.0-r34' \
    && addgroup -S coparking \
    && adduser -S coparking -G coparking

EXPOSE 8080

COPY --from=build --chown=coparking:coparking /workspace/app.jar /app/app.jar

USER coparking

HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
    CMD wget -q -O /dev/null http://localhost:8080/vehicle-management/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
