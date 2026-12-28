# Stage 1: Build JAR and extract Spring Boot layers using Java 25
FROM eclipse-temurin:25-jdk-alpine AS builder

# Bring in Maven without pulling a second JDK into the Temurin 25 image
COPY --from=maven:3.9-eclipse-temurin-21-alpine /usr/share/maven /usr/share/maven
ENV MAVEN_HOME=/usr/share/maven
ENV PATH="${MAVEN_HOME}/bin:${PATH}"

WORKDIR /workspace

COPY pom.xml ./
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -DskipTests package \
    && mv target/*.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --layers --destination extracted

# Stage 2: Minimal Java 25 JRE runtime tuned for fast cold starts on Azure Container Apps
FROM eclipse-temurin:25-jre-alpine

# Note: Local uploads under ../imageResource/ (see ImageUploadController.java and
# StaticResourceConfig.java) are stored on ephemeral container storage and are lost
# whenever Azure Container Apps scales to zero or restarts a revision.
RUN addgroup -S app && adduser -S app -G app

WORKDIR /app

COPY --from=builder --chown=app:app /workspace/extracted/dependencies/ ./
COPY --from=builder --chown=app:app /workspace/extracted/spring-boot-loader/ ./
COPY --from=builder --chown=app:app /workspace/extracted/snapshot-dependencies/ ./
COPY --from=builder --chown=app:app /workspace/extracted/application/ ./

ENV SPRING_PROFILES_ACTIVE=prod
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+UseSerialGC -XX:TieredStopAtLevel=1"

EXPOSE 8080

USER app

ENTRYPOINT ["java", "-jar", "app.jar"]
