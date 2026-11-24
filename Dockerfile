# ---- Build: compile and split the jar into layers ---------------------------------------------------------
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# Dependencies change far less often than sources, so they get their own cached layer.
RUN ./mvnw -B -q dependency:go-offline
COPY src/ src/
# Tests run in CI (they need Docker for Testcontainers), not inside the image build.
RUN ./mvnw -B -q package -DskipTests \
    && java -Djarmode=tools -jar target/smartfridge-*.jar extract --layers \
        --destination extracted --application-filename application.jar

# ---- Runtime: JRE only, non-root -------------------------------------------------------------------------
FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S app && adduser -S -G app app
WORKDIR /app
# Libraries first, application code last, so a code change only replaces the small last layer.
# (The spring-boot-loader and snapshot-dependencies layers are empty for this project and are not copied.)
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./
USER app
# Heap follows the container's memory limit instead of a hardcoded -Xmx.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "application.jar"]
