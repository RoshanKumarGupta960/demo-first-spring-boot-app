# Multi-stage Docker build - Maven build stage
FROM maven:3.9.4-eclipse-temurin-17 AS builder

WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -DskipTests
COPY src ./src
RUN mvn clean package -DskipTests

# Runtime stage
FROM eclipse-temurin:17.0.8_7-jre

LABEL maintainer="Payment Service Team" version="1.0.0"

WORKDIR /app
RUN groupadd -r paymentservice && useradd -r -g paymentservice paymentservice
COPY --from=builder /app/target/paypal-payment-service-1.0.0.jar app.jar
RUN mkdir -p /app/logs /app/config && chown -R paymentservice:paymentservice /app

USER paymentservice
EXPOSE 8081

ENV JAVA_OPTS="-Xms512m -Xmx1024m -XX:+UseG1GC -Dspring.profiles.active=docker"
ENV DB_HOST=mysql DB_PORT=3306 DB_NAME=payment_db DB_USER=root DB_PASS=root
ENV KAFKA_SERVERS=kafka:29092 PAYPAL_MODE=SANDBOX APP_ENV=docker

ENTRYPOINT ["java", "-jar", "app.jar"]
