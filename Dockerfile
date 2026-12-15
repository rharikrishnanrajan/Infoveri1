# syntax=docker/dockerfile:1

FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace

COPY dms-backend/mvnw dms-backend/pom.xml ./
COPY dms-backend/.mvn .mvn
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline

COPY dms-backend/src src
RUN ./mvnw -B clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -S app && adduser -S app -G app

COPY --from=build /workspace/target/dms-backend-*.jar /app/app.jar
RUN chown app:app /app/app.jar

USER app:app

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+UseG1GC -Djava.security.egd=file:/dev/./urandom"
EXPOSE 8080

ENTRYPOINT ["java","-jar","/app/app.jar"]
