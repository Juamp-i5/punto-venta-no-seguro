# --- Imagen de build ---
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

# Cache de dependencias
COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B clean package -DskipTests

# --- Imagen de ejecucion ---
FROM eclipse-temurin:21-jre

WORKDIR /app

RUN groupadd --system app \
    && useradd --system --gid app --no-create-home --shell /usr/sbin/nologin app \
    && mkdir -p /app/logs /app/uploads \
    && chown -R app:app /app/logs /app/uploads

COPY --from=build --chown=root:root /app/target/punto-venta-backend.jar app.jar

USER app

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
