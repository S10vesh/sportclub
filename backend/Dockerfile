FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY maven-settings.xml /root/.m2/settings.xml
COPY src ./src
RUN --mount=type=cache,target=/root/.m2/repository mvn -B -ntp -DskipTests package
FROM eclipse-temurin:21-jre-jammy
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* && groupadd -r fitness && useradd -r -g fitness fitness
WORKDIR /app
COPY --from=build /build/target/fitness-booking-backend-1.0.0.jar app.jar
USER fitness
EXPOSE 8080
ENTRYPOINT ["java","-XX:MaxRAMPercentage=75","-jar","app.jar"]
