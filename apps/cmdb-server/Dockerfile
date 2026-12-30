# 빌드에는 JDK를, 실행에는 JRE를 쓴다.
FROM eclipse-temurin:17-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
RUN sh mvnw -q -DskipTests package

FROM eclipse-temurin:17-jre
RUN useradd --system --uid 10001 cmdb && mkdir -p /data/files /data/logs && chown -R cmdb /data
COPY --from=build /src/target/cmdb-server-*.jar /app/cmdb-server.jar
USER cmdb
ENV CMDB_FILE_DIR=/data/files
VOLUME /data
EXPOSE 8090
HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --retries=6 \
    CMD curl -fsS http://127.0.0.1:8090/actuator/health || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "/app/cmdb-server.jar"]
