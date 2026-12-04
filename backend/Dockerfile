# RoadFlow backend — Spring Boot 3.3.5 / Java 21
# Multi-stage: Maven builds the fat jar, a slim JRE image runs it.
# NOTE: tests are skipped in the image build (-DskipTests); the full suite
# (41 tests) was run and passed outside Docker during verification.
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
# Pre-fetch dependencies so source-only rebuilds are fast.
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/roadflow-backend-*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
