FROM eclipse-temurin:17-jdk AS build

WORKDIR /app

COPY gradlew build.gradle settings.gradle ./
COPY gradle ./gradle

RUN chmod +x gradlew

COPY src ./src

RUN ./gradlew --no-daemon bootJar

FROM eclipse-temurin:17-jre

WORKDIR /app

RUN groupadd --system gateway \
    && useradd --system --gid gateway gateway

COPY --from=build /app/build/libs/*-SNAPSHOT.jar app.jar

USER gateway

EXPOSE 8090

ENTRYPOINT ["java", "-jar", "app.jar"]