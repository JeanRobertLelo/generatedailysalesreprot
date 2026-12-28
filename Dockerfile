# 1) Compilation (dépendances mises en cache tant que pom.xml ne change pas)
FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests \
 && java -Djarmode=tools -jar target/application.jar extract --layers --destination /layers

# 2) JRE sur mesure : uniquement les modules utiles
FROM eclipse-temurin:21-jdk-alpine AS jre
RUN jlink --strip-debug --no-header-files --no-man-pages --compress=zip-6 \
  --add-modules java.base,java.desktop,java.instrument,java.logging,java.management,java.naming,java.net.http,java.prefs,java.scripting,java.security.jgss,java.security.sasl,java.sql,java.sql.rowset,java.transaction.xa,java.xml,jdk.charsets,jdk.crypto.ec,jdk.management,jdk.unsupported,jdk.zipfs \
  --output /jre

# 3) Image finale : Alpine + JRE + application, sans Maven ni JDK
FROM alpine:3.22
RUN addgroup -S app && adduser -S app -G app
COPY --from=jre /jre /opt/jre
WORKDIR /app
COPY --from=build /layers/dependencies/ ./
COPY --from=build /layers/spring-boot-loader/ ./
COPY --from=build /layers/snapshot-dependencies/ ./
COPY --from=build /layers/application/ ./
USER app
EXPOSE 8082
ENTRYPOINT ["/opt/jre/bin/java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-jar", "application.jar"]
