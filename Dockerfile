# Same Maven version as .mvn/wrapper
FROM maven:3.10.2-eclipse-temurin-21 AS build
WORKDIR /build

# Its own layer: downloaded again only when pom.xml changes
COPY pom.xml ./
RUN mvn -B -ntp dependency:go-offline

# Tests need Docker, so they run before the image is built, not in it
COPY src/main ./src/main
RUN mvn -B -ntp package -Dmaven.test.skip=true \
    && java -Djarmode=tools -jar target/*.jar extract --layers --application-filename app.jar --destination layers


FROM eclipse-temurin:21.0.13.1_2-jre-alpine-3.24
RUN addgroup -S -g 10001 app && adduser -S -D -H -u 10001 -G app app
WORKDIR /app

# From the least to the most often changed
COPY --from=build /build/layers/dependencies/ ./
COPY --from=build /build/layers/spring-boot-loader/ ./
COPY --from=build /build/layers/snapshot-dependencies/ ./
COPY --from=build /build/layers/application/ ./

# The heap is a share of the container's memory limit. Replace the variable to change it
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:+ExitOnOutOfMemoryError"
USER 10001:10001
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=4 \
    CMD ["wget", "-q", "-O", "/dev/null", "http://127.0.0.1:8080/actuator/health"]
ENTRYPOINT ["java", "-jar", "app.jar"]
