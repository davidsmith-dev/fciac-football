# ---- build stage ----
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q package -DskipTests

# ---- run stage ----
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/target/fciac-football-1.0.jar app.jar
ENV DB_PATH=/app/data/fciac.db
VOLUME /app/data
# Containers cannot open a desktop window, so Docker runs the console menu version.
CMD ["java", "-cp", "app.jar", "fciac.App"]
