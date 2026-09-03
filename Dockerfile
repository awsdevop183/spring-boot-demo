# Build stage - compiles the jar. Not shipped in the final image.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q clean package -DskipTests

# Runtime stage - just a JRE and the jar, nothing else.
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/target/student-manager.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
