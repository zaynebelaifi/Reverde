FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --create-home recovery
COPY --from=build --chown=recovery:recovery /workspace/target/recovery-service-0.0.1-SNAPSHOT.jar /app/recovery-service.jar
USER recovery
EXPOSE 8084
ENTRYPOINT ["java", "-jar", "/app/recovery-service.jar"]
