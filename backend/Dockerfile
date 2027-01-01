FROM maven:3-eclipse-temurin-25 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src/main src/main
RUN mvn -B -q package -Dmaven.test.skip=true \
    && java -Djarmode=tools -jar target/cineverse-*.jar extract --layers --destination layers \
    && mv layers/application/cineverse-*.jar layers/application/cineverse.jar

FROM eclipse-temurin:25-jre
WORKDIR /app
# Layers go from rarely to often changed, so a code change only replaces the last one.
COPY --from=build /build/layers/dependencies/ ./
COPY --from=build /build/layers/spring-boot-loader/ ./
COPY --from=build /build/layers/snapshot-dependencies/ ./
COPY --from=build /build/layers/application/ ./
ENV CINEVERSE_DATA_DIR=/data
USER 1000:1000
EXPOSE 8080
# The image has no curl; bash's own sockets avoid installing a package just for the health check.
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --start-interval=3s --retries=3 \
    CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/8080 && printf 'GET /actuator/health HTTP/1.0\\r\\n\\r\\n' >&3 && head -n 1 <&3 | grep -q ' 200'"]
ENTRYPOINT ["java", "-jar", "cineverse.jar"]
