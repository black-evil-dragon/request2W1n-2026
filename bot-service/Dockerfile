FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B package

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
RUN useradd --system --uid 10001 bot
COPY --from=build /app/target/bot-service-0.0.1-SNAPSHOT.jar app.jar
USER bot
ENV BOT_BIND=0.0.0.0
EXPOSE 8091
ENTRYPOINT ["java", "-Xms16m", "-Xmx96m", "-XX:+UseSerialGC", "-jar", "app.jar"]
