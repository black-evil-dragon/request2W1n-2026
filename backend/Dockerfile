# === INSTALL DEPS ===
FROM eclipse-temurin:21-jdk-jammy AS deps
WORKDIR /app

COPY .mvn/ .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw

RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw dependency:go-offline -B



# === COMPILE ===
FROM deps AS builder
WORKDIR /app

COPY src ./src

RUN --mount=type=cache,target=/root/.m2 ./mvnw clean package -DskipTests



# === EXTRACTOR ===
FROM eclipse-temurin:21-jre-jammy AS extractor

WORKDIR /app
COPY --from=builder /app/target/core-0.0.1-SNAPSHOT.jar app.jar

RUN java -Djarmode=layertools -jar app.jar extract



# === RUN ===
FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

COPY --from=extractor /app/dependencies/ ./
COPY --from=extractor /app/spring-boot-loader/ ./
COPY --from=extractor /app/snapshot-dependencies/ ./
COPY --from=extractor /app/application/ ./


ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]