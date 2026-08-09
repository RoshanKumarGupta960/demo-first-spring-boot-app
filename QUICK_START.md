# PayPal Payment Service - Quick Start Guide

## 🚀 5-Minute Setup

### Prerequisites
- Docker & Docker Compose installed
- Internet connection
- PayPal Developer Account (https://developer.paypal.com)

### Step 1: Get PayPal Credentials
1. Visit https://developer.paypal.com/dashboard
2. Create a Sandbox Business account
3. Copy your Client ID and Client Secret

### Step 2: Clone and Configure
```bash
cd paypal-payment-service
cp .env.example .env
```
Edit `.env` with your PayPal credentials:
```env
PAYPAL_CLIENT_ID=your-sandbox-client-id
PAYPAL_CLIENT_SECRET=your-sandbox-client-secret
PAYPAL_MODE=SANDBOX
```

### Step 3: Start Services
```bash
docker-compose up -d
```
Wait 30-60 seconds for services to start.

### Step 4: Verify Services
```bash
docker-compose ps
```
All services should show "Up" status.

### Step 5: Access the Application
- **API Documentation**: http://localhost:8081/api/v1/swagger-ui.html
- **Prometheus Metrics**: http://localhost:9090
- **Grafana Dashboard**: http://localhost:3000 (admin/admin)

---

## 📝 API Usage Examples

### Test with cURL

#### 1. Create a Payment Order
```bash
curl -X POST http://localhost:8081/api/v1/payments/create \
  -H "Content-Type: application/json" \
  -d '{
    "amount": 99.99,
    "currency": "USD",
    "description": "Test Product",
    "payerEmail": "test@example.com"
  }'
```

**Response (Copy the `paypalOrderId` and `approvalUrl`):**
```json
{
  "id": 1,
  "paypalOrderId": "3LC50953469728723",
  "amount": 99.99,
  "currency": "USD",
  "status": "CREATED",
  "approvalUrl": "https://www.sandbox.paypal.com/checkoutnow?token=3LC50953469728723",
  "createdAt": "2024-01-15T10:30:00"
}
```

#### 2. Capture the Payment
```bash
curl -X POST "http://localhost:8081/api/v1/payments/capture?token=3LC50953469728723"
```

**Response:**
```json
{
  "id": 1,
  "paypalOrderId": "3LC50953469728723",
  "amount": 99.99,
  "currency": "USD",
  "status": "CAPTURED",
  "capturedAt": "2024-01-15T10:31:00"
}
```

#### 3. Get Payment Details
```bash
curl http://localhost:8081/api/v1/payments/1
```

#### 4. Check Service Health
```bash
curl http://localhost:8081/api/v1/payments/health
```

### Test with Postman

1. Download Postman: https://www.postman.com/downloads/
2. Import the OpenAPI spec: http://localhost:8081/api/v1/v3/api-docs
3. Adjust the `server` URL to: `http://localhost:8081/api/v1`
4. Test endpoints from the imported collection

### Test with Python
```python
import requests
import json

BASE_URL = "http://localhost:8081/api/v1"

# 1. Create payment
response = requests.post(
    f"{BASE_URL}/payments/create",
    json={
        "amount": 99.99,
        "currency": "USD",
        "description": "Test Product",
        "payerEmail": "test@example.com"
    }
)
payment = response.json()
print(f"Created payment: {payment['paypalOrderId']}")

# 2. Capture payment
capture_response = requests.post(
    f"{BASE_URL}/payments/capture",
    params={"token": payment['paypalOrderId']}
)
captured = capture_response.json()
print(f"Captured payment: {captured['status']}")

# 3. Get payment details
details = requests.get(f"{BASE_URL}/payments/{payment['id']}")
print(f"Payment details: {details.json()}")
```

---

## 📊 Monitoring

### Prometheus Queries
```promql
# Payment request rate
rate(http_server_requests_seconds_count{uri="/api/v1/payments/create"}[5m])

# Payment error rate
rate(http_server_requests_seconds_count{uri="/api/v1/payments/create",status=~"5.."}[5m])

# Circuit breaker state (0=CLOSED, 1=OPEN, 2=HALF_OPEN)
resilience4j_circuitbreaker_state{name="paypalService"}

# Database connection pool usage
hikaricp_connections_active / hikaricp_connections_max
```

### View Application Logs
```bash
# Real-time logs
docker-compose logs -f payment-service

# Last 100 lines
docker-compose logs --tail=100 payment-service

# View specific service logs
docker-compose logs mysql
docker-compose logs kafka
```

### View Database
```bash
# Access MySQL CLI
docker exec -it payment-db mysql -u root -p payment_db
# Password: root

# List payments
SELECT * FROM payments;

# Payment statistics
SELECT status, COUNT(*) as count, SUM(amount) as total
FROM payments
GROUP BY status;
```

### View Kafka Messages
```bash
# List topics
docker exec payment-kafka kafka-topics.sh --bootstrap-server localhost:9092 --list

# View payment-events topic
docker exec payment-kafka kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 \
  --topic payment-events \
  --from-beginning
```

---

## 🧪 Testing

### Run Tests
```bash
# Run all tests
mvn test

# Run specific test
mvn test -Dtest=PayPalServiceTest

# Run with coverage
mvn clean test jacoco:report
# Report: target/site/jacoco/index.html
```

### Test Circuit Breaker

Stop PayPal API simulation and trigger circuit breaker:
```bash
# Stop the payment service
docker-compose pause payment-service

# Try to create payment (will fail)
curl -X POST http://localhost:8081/api/v1/payments/create \
  -H "Content-Type: application/json" \
  -d '{"amount": 50.00, "currency": "USD"}'

# Check circuit breaker status
curl http://localhost:8081/api/v1/actuator/circuitbreakers/paypalService

# Resume service
docker-compose unpause payment-service
```

---

## 🐛 Common Issues & Fixes

### Issue: "Connection refused" error
**Solution:**
```bash
# Wait for services to fully start
sleep 30

# Verify services are running
docker-compose ps

# Check service logs
docker-compose logs payment-service
```

### Issue: "PayPal service temporarily unavailable"
**Solution:**
- Circuit breaker is active (service recovered, try again)
- Check PayPal credentials in .env
- Check PAYPAL_MODE is set to SANDBOX

```bash
# Restart the service
docker-compose restart payment-service
```

### Issue: Database connection error
**Solution:**
```bash
# Check MySQL logs
docker-compose logs mysql

# Restart MySQL
docker-compose restart mysql

# Wait 10 seconds and restart payment service
sleep 10
docker-compose restart payment-service
```

### Issue: Kafka connection error
**Solution:**
```bash
# Restart Kafka and Zookeeper
docker-compose restart zookeeper kafka

# Wait for recovery
sleep 15

# Restart payment service
docker-compose restart payment-service
```

### Issue: Port already in use
**Solution:**
```bash
# Find process using port 8081
lsof -i :8081  # macOS/Linux
netstat -ano | findstr :8081  # Windows

# Stop the service and restart
docker-compose down
docker-compose up -d
```

---

## 📚 Next Steps

### 1. Explore the API
- Visit: http://localhost:8081/api/v1/swagger-ui.html
- Try all endpoints
- Review request/response schemas

### 2. Review Code Structure
```
src/main/java/com/example/demo/
├── controller/     # REST API endpoints
├── service/        # Business logic
├── repository/     # Database access
├── entity/         # JPA entities
├── event/          # Kafka events
├── config/         # Spring configurations
└── exception/      # Exception handling
```

### 3. Study Configuration
```yaml
# src/main/resources/application.yml
- Database settings
- Kafka settings
- PayPal settings
- Circuit breaker settings
```

### 4. Review Tests
```java
// src/test/java/com/example/demo/service/PayPalServiceTest.java
- Mock PayPal API
- Test payment creation
- Test payment capture
- Test error handling
```

### 5. Monitor Production
- Set up Grafana dashboards
- Configure alerts in Prometheus
- Monitor circuit breaker state
- Track payment metrics

---

## 📞 Support

### Getting Help
1. Check logs: `docker-compose logs payment-service`
2. Review README.md for detailed documentation
3. Check DEPLOYMENT_GUIDE.md for architecture details
4. Search existing issues on GitHub

### Useful Commands

```bash
# View all container status
docker-compose ps

# View all logs
docker-compose logs

# Restart all services
docker-compose restart

# Stop all services (keep data)
docker-compose stop

# Stop and remove all services (remove data)
docker-compose down

# View specific service logs
docker-compose logs payment-service

# Execute command in container
docker exec -it payment-service bash

# View environment variables in container
docker exec payment-service env | grep PAYPAL
```

---

## 🔒 Security Reminders

⚠️ **Never commit `.env` file with real credentials**

```bash
# Ensure .env is in .gitignore
echo ".env" >> .gitignore
git add .gitignore
```

⚠️ **Rotate PayPal credentials regularly**

⚠️ **Use strong database passwords in production**

⚠️ **Enable HTTPS/TLS in production**

---

## 📖 Additional Resources

- **Full Documentation**: README.md
- **Deployment Guide**: DEPLOYMENT_GUIDE.md
- **API Documentation**: http://localhost:8081/api/v1/swagger-ui.html
- **PayPal Docs**: https://developer.paypal.com/docs
- **Spring Boot Docs**: https://spring.io/projects/spring-boot

---

**Ready to start? Run this one command:**
```bash
docker-compose up -d && sleep 30 && echo "Visit http://localhost:8081/api/v1/swagger-ui.html"
```

Happy payment processing! 💳