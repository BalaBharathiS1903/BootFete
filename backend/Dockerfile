FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B package -DskipTests

FROM eclipse-temurin:17-jre-alpine
RUN addgroup -S bootfeet && adduser -S bootfeet -G bootfeet
WORKDIR /app
RUN mkdir -p /app/storage && chown -R bootfeet:bootfeet /app
COPY --from=build --chown=bootfeet:bootfeet /app/target/*.jar app.jar
USER bootfeet
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=45s --retries=5 \
  CMD wget -qO- http://127.0.0.1:8080/api/public/health || exit 1
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
