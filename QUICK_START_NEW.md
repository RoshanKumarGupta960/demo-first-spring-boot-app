Quick Start

Prerequisites
- Docker & Docker Compose
- Internet connection
- PayPal Developer Account

Setup (5 minutes)

1. Get PayPal credentials
   Visit https://developer.paypal.com/dashboard
   Create a Sandbox account, copy Client ID and Secret

2. Clone and configure
   cd paypal-payment-service
   cp .env.example .env
   Edit .env with your PayPal credentials

3. Start services
   docker-compose up -d
   Wait 30-60 seconds for services to start

4. Verify
   docker-compose ps
   All services should show "Up"

5. Access application
   API: http://localhost:8081/api/v1/swagger-ui.html
   Prometheus: http://localhost:9090
   Grafana: http://localhost:3000 (admin/admin)

Test the API

Create payment:
  curl -X POST http://localhost:8081/api/v1/payments/create \
    -H "Content-Type: application/json" \
    -d '{"amount": 99.99, "currency": "USD", "description": "Test"}'

Copy the paypalOrderId from response and capture:
  curl -X POST "http://localhost:8081/api/v1/payments/capture?token=<orderId>"

Get payment details:
  curl http://localhost:8081/api/v1/payments/1

Common Commands

View logs:
  docker-compose logs -f payment-service
  docker-compose logs mysql
  docker-compose logs kafka

Restart services:
  docker-compose restart payment-service
  docker-compose restart mysql

Stop everything:
  docker-compose down

View database:
  docker exec -it payment-db mysql -u root -p payment_db
  password: root
  mysql> SELECT * FROM payments;

Check Kafka:
  docker exec payment-kafka kafka-topics.sh --bootstrap-server localhost:9092 --list

View circuit breaker status:
  curl http://localhost:8081/api/v1/actuator/circuitbreakers/paypalService

Troubleshooting

"Connection refused" error
  Wait 60 seconds for services to fully start
  docker-compose ps
  docker-compose logs payment-service

"PayPal service unavailable"
  Circuit breaker is active. Try again after 10 seconds
  Check PayPal credentials in .env
  docker-compose restart payment-service

Database connection error
  docker-compose restart mysql
  docker-compose restart payment-service

Kafka connection error
  docker-compose restart zookeeper kafka
  docker-compose restart payment-service

Port already in use
  docker-compose down
  docker-compose up -d

Local Development

Instead of Docker, run locally:

  mvn clean install
  
Start MySQL:
  docker run -d --name mysql-payment \
    -e MYSQL_ROOT_PASSWORD=root \
    -e MYSQL_DATABASE=payment_db \
    -p 3306:3306 mysql:8.0

Start Kafka:
  docker-compose up -d zookeeper kafka

Set environment:
  export PAYPAL_CLIENT_ID="your-id"
  export PAYPAL_CLIENT_SECRET="your-secret"

Run application:
  mvn spring-boot:run

Next Steps

1. Review API documentation at http://localhost:8081/api/v1/swagger-ui.html
2. Check code structure in src/main/java
3. Run tests: mvn test
4. Read README.md for full documentation
5. See DEPLOYMENT_GUIDE.md for production setup
