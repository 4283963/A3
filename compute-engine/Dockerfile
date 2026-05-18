FROM maven:3.9.6-eclipse-temurin-17 AS builder

WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline

COPY src ./src
RUN mvn package -DskipTests

FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

RUN apk add --no-cache g++ make

COPY --from=builder /app/target/compute-engine-1.0.0.jar app.jar
COPY ../shared/cpp-lib /app/native-src

RUN cd /app/native-src && make && \
    cp libsmithwaterman.so /app/native/ 2>/dev/null || true && \
    cp libsmithwaterman.dylib /app/native/ 2>/dev/null || true

EXPOSE 8082

CMD ["java", "-jar", "app.jar"]
