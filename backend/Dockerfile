FROM maven:3.9.5-eclipse-temurin-21
WORKDIR /app
COPY pom.xml .
# Pre-fetch dependencies to speed up subsequent builds
RUN mvn dependency:go-offline

COPY src ./src
# Run with jetty
CMD ["mvn", "jetty:run"]
