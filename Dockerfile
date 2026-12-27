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

FROM runtime AS server
COPY --from=build /build/target/*-server.jar server.jar
RUN mkdir /app/data && chown 10001:10001 /app/data
USER 10001:10001
VOLUME ["/app/data"]
ENTRYPOINT ["java", "-jar", "server.jar"]
