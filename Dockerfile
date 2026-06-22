# Build stage: compile and package with Maven
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn -B -q package

# Runtime stage: run the packaged jar on a slim JRE
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/target/uno-cli.jar ./uno-cli.jar

ENTRYPOINT ["java", "-jar", "uno-cli.jar"]
CMD ["--bots", "3", "--games", "1", "--quiet"]
