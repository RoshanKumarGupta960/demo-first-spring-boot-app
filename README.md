# PayPal Payment Integration Service

A Spring Boot microservice for PayPal payment integration with circuit breaker resilience, Kafka event streaming, monitoring, and API documentation.

## Getting Started

Clone the repo and set up environment:

    cp .env.example .env
    # Edit .env with your PayPal credentials

Start everything with Docker:

    docker-compose up -d
    docker-compose ps

Access the application:
- API: http://localhost:8081/api/v1/swagger-ui.html
- Prometheus: http://localhost:9090
- Grafana: http://localhost:3000 (admin/admin)

## Local Development

    mvn clean install
    mvn spring-boot:run

You'll need MySQL, Kafka, and Zookeeper running. See docker-compose.yml for setup.

## API Usage

Create a payment:

    curl -X POST http://localhost:8081/api/v1/payments/create \
      -H "Content-Type: application/json" \
      -d '{"amount": 99.99, "currency": "USD", "description": "Test"}'

Capture the payment (use the returned paypalOrderId):

    curl -X POST "http://localhost:8081/api/v1/payments/capture?token=<orderId>"

Get payment details:

    curl http://localhost:8081/api/v1/payments/{id}

## Configuration

Environment variables (see .env.example):

- DB_HOST, DB_PORT, DB_NAME, DB_USER, DB_PASS - Database config
- KAFKA_SERVERS - Kafka connection
- PAYPAL_CLIENT_ID, PAYPAL_CLIENT_SECRET - PayPal API credentials
- PAYPAL_MODE - SANDBOX or LIVE

Application settings in src/main/resources/application.yml

## Testing

    mvn test
    mvn test -Dtest=PayPalServiceTest

## Monitoring

Actuator endpoints:
- http://localhost:8081/api/v1/actuator/health
- http://localhost:8081/api/v1/actuator/metrics
- http://localhost:8081/api/v1/actuator/prometheus

Prometheus queries at http://localhost:9090

## Troubleshooting

Check logs:

    docker-compose logs -f payment-service
    docker-compose logs mysql
    docker-compose logs kafka

Verify database:

    docker exec -it payment-db mysql -u root -p payment_db
    mysql> SELECT * FROM payments;

Check Kafka topics:

    docker exec payment-kafka kafka-topics.sh --bootstrap-server localhost:9092 --list

If circuit breaker is open:

    curl http://localhost:8081/api/v1/actuator/circuitbreakers/paypalService
    docker-compose restart payment-service

## Deployment

Build Docker image:

    docker build -t paypal-payment-service:1.0.0 .

For production:
- Use AWS RDS MySQL
- Use managed Kafka (AWS MSK)
- Set PAYPAL_MODE=LIVE
- Configure proper SSL/TLS
- Enable CloudWatch monitoring
- Set up Auto Scaling

See DEPLOYMENT_GUIDE.md for more details.

## Architecture

- Controller Layer: REST endpoints
- Service Layer: PayPalService with circuit breaker
- Repository Layer: Data access with Spring Data JPA
- Entity Layer: PaymentEntity with database mapping
- Event Layer: Kafka event publishing
- Configuration: PayPal, Kafka, OpenAPI settings

Database schema includes payments table with audit trail.

## Tech Stack

- Java 17, Spring Boot 3.2
- MySQL 8.0, Spring Data JPA
- Apache Kafka, Spring Kafka
- Resilience4j Circuit Breaker
- PayPal Checkout SDK
- Prometheus, Grafana
- Docker & Docker Compose
- JUnit 5, Mockito

## Resources

- PayPal: https://developer.paypal.com
- Spring Boot: https://spring.io/projects/spring-boot
- Kafka: https://kafka.apache.org
- Prometheus: https://prometheus.io

Version 1.0.0