FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -B -ntp dependency:go-offline
COPY src src
RUN ./mvnw -B -ntp package -DskipTests && mv target/order-delivery-service-*.jar app.jar

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN adduser -D app
USER app
COPY --from=build /build/app.jar .
# Sized for a container with 512 MB of memory.
ENTRYPOINT ["java", "-XX:+UseSerialGC", "-Xmx160m", "-XX:MaxMetaspaceSize=160m", "-XX:TieredStopAtLevel=1", "-jar", "app.jar"]
