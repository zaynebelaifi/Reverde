FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B package -Dmaven.test.skip=true

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/target/incident-service-0.0.1-SNAPSHOT.jar app.jar
USER 10001:10001
EXPOSE 18083
ENTRYPOINT ["java", "-Xmx256m", "-jar", "/app/app.jar"]
