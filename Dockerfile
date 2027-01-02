FROM maven:3.9-eclipse-temurin-11 AS build
WORKDIR /build
COPY pom.xml .
COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp verify

FROM eclipse-temurin:11-jre AS runtime
WORKDIR /app
COPY --from=build /build/target/lib/ lib/

FROM runtime AS client
COPY --from=build /build/target/*-client.jar client.jar
USER 10001:10001
ENTRYPOINT ["java", "-jar", "client.jar"]

FROM runtime AS server-runtime
COPY --from=build /build/target/*-server.jar server.jar
RUN mkdir /app/data && chown 10001:10001 /app/data
USER 10001:10001
VOLUME ["/app/data"]
ENTRYPOINT ["java", "-jar", "server.jar"]

FROM build AS e2e
ARG E2E_RUN
RUN --mount=type=cache,target=/root/.m2 \
    --mount=from=server-runtime,source=/opt/java/openjdk,target=/jre \
    --mount=from=server-runtime,source=/app,target=/app,rw <<'EOF'
set -eu
(cd /app && exec /jre/bin/java -jar server.jar) &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
url=http://127.0.0.1:8080
curl -fsS --retry 15 --retry-delay 1 --retry-all-errors --max-time 3 \
    -H 'Content-Type: application/json' \
    -d '{"user":"00000000-0000-4000-8000-000000000001"}' "$url/list" >/dev/null
status=0
mvn -B -ntp -Dtest=LinkListE2E "-De2e.url=$url" test || status=$?
echo "$status" > target/exit-code
EOF

FROM scratch AS e2e-reports
COPY --from=e2e /build/target/surefire-reports/TEST-*.LinkListE2E.xml /
COPY --from=e2e /build/target/exit-code /

FROM server-runtime AS server
