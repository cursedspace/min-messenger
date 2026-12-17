FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app

COPY pom.xml .
COPY messenger-core/pom.xml messenger-core/pom.xml
COPY messenger-server/pom.xml messenger-server/pom.xml
COPY messenger-client/pom.xml messenger-client/pom.xml

RUN mvn -B -pl messenger-core,messenger-server -am dependency:go-offline

COPY messenger-core/src messenger-core/src
COPY messenger-server/src messenger-server/src

RUN mvn -B -pl messenger-core,messenger-server -am clean package -DskipTests

FROM eclipse-temurin:25-jre-alpine
WORKDIR /app

COPY --from=build /app/messenger-server/target/*.jar app.jar
EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=3s --start-period=30s --retries=5 \
  CMD wget -qO- http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]