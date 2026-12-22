FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/
RUN sed -i 's/\r$//' mvnw && sh mvnw -B -ntp clean verify -DfailIfNoTests=true && cp target/*.jar /app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app.jar app.jar
USER 10001
EXPOSE 10000
CMD ["sh", "-c", "exec java -XX:MaxRAMPercentage=60 -jar app.jar --server.port=${PORT:-10000} --server.address=0.0.0.0"]
