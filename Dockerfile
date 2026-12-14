FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN ./gradlew --no-daemon dependencies > /dev/null
COPY src/main src/main
RUN ./gradlew --no-daemon bootJar \
    && java -Djarmode=tools -jar build/libs/QuizAbfahrt-0.0.1-SNAPSHOT.jar extract --layers --launcher --destination /app

FROM eclipse-temurin:21-jre
RUN useradd --system --no-create-home quiz
WORKDIR /app
COPY --from=build /app/dependencies/ ./
COPY --from=build /app/spring-boot-loader/ ./
COPY --from=build /app/snapshot-dependencies/ ./
COPY --from=build /app/application/ ./
USER quiz
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=50"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
