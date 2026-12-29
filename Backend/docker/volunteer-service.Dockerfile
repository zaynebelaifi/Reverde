FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,id=reverde-m2,target=/root/.m2 mvn -B package -Dmaven.test.skip=true

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/target/volunteer-service-0.0.1-SNAPSHOT.jar app.jar
USER 10001:10001
EXPOSE 8085
ENTRYPOINT ["java", "-Xmx256m", "-jar", "/app/app.jar"]
