FROM eclipse-temurin:21-jdk

WORKDIR /app
COPY . .

RUN if ! ls build/libs/*.jar >/dev/null 2>&1; then \
        chmod +x ./gradlew && \
        ./gradlew clean build -x test --no-daemon; \
    fi && \
    JAR_FILE=$(find build/libs -maxdepth 1 -type f -name "*.jar" ! -name "*-plain.jar" | head -n 1) && \
    if [ -z "$JAR_FILE" ]; then \
        echo "Executable Spring Boot jar not found in build/libs"; \
        exit 1; \
    fi && \
    cp "$JAR_FILE" app.jar

HEALTHCHECK --interval=30s --timeout=10s --start-period=15s --retries=3 \
  CMD curl -f http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
