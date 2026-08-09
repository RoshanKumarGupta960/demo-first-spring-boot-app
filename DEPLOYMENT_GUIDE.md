Deployment Guide

Architecture

Payment Service runs with these components:
- Spring Boot application on port 8081
- MySQL database for persistence  
- Kafka for event streaming
- Prometheus for metrics
- Circuit breaker for resilience

Database Schema

payments table:
  id (bigint, primary key)
  paypal_order_id (varchar, unique)
  amount (decimal)
  currency (varchar)
  status (varchar)
  payer_email (varchar)
  created_at (timestamp)
  updated_at (timestamp)
  captured_at (timestamp)

Indexes on: paypal_order_id, status, created_at

Deployment Options

Docker Compose (Development)
  docker-compose up -d
  Runs full stack: MySQL, Kafka, Zookeeper, Prometheus, Grafana, Payment Service

Docker Single Container
  docker build -t paypal-payment-service:1.0.0 .
  docker run -e DB_HOST=mysql-host -e PAYPAL_CLIENT_ID=xxx ...

Kubernetes (Production)
  kubectl apply -f deployment.yaml
  Configure RDS MySQL
  Configure managed Kafka
  Use Secrets for credentials

AWS ECS (Production)
  Create task definition with RDS MySQL, MSK Kafka
  Use CloudWatch for logging
  Configure Auto Scaling groups

Production Checklist

Database:
  Use AWS RDS MySQL with multi-AZ
  Enable automated backups
  Configure security group

Kafka:
  Use AWS MSK managed Kafka
  Enable encryption
  Configure auto-scaling

Application:
  Set PAYPAL_MODE=LIVE
  Enable SSL/TLS
  Configure logging to CloudWatch
  Set up Auto Scaling

Monitoring:
  Configure CloudWatch alarms
  Set up Prometheus scraping
  Create Grafana dashboards
  Monitor circuit breaker state

Security:
  Use AWS Secrets Manager for credentials
  Enable VPC for network isolation
  Configure WAF rules
  Enable CloudTrail logging

Key Metrics to Monitor

HTTP Request Rate:
  rate(http_server_requests_seconds_count[5m])

Error Rate:
  rate(http_server_requests_seconds_count{status=~"5.."}[5m])

Response Time (P95):
  histogram_quantile(0.95, http_server_requests_seconds)

Circuit Breaker State:
  resilience4j_circuitbreaker_state

Database Connections:
  hikaricp_connections_active

Kafka Consumer Lag:
  kafka_consumer_lag

Scaling

Horizontal:
  Run multiple Payment Service instances behind load balancer
  Database connection pooling (HikariCP)
  Kafka handles distributed event processing

Vertical:
  Adjust container memory and CPU limits
  Tune JVM heap size: -Xms512m -Xmx1024m

Database:
  Add read replicas for scaling reads
  Use connection pooling
  Add indexes for slow queries

Troubleshooting

High Memory:
  Check heap dump
  Review cached data
  Adjust heap size

High CPU:
  Profile with JFR
  Check circuit breaker state
  Review query performance

Database Locks:
  Check PROCESSLIST
  Identify blocking queries
  Optimize long-running operations

Connection Pool Exhaustion:
  Increase pool size
  Check for connection leaks
  Monitor active connections

Circuit Breaker Always Open:
  Check PayPal API status
  Verify credentials
  Check network connectivity

Disaster Recovery

Database Backups:
  Use RDS automated backups
  Set retention to 35+ days
  Test restore procedures

Circuit Breaker Recovery:
  Automatic transition from OPEN to HALF_OPEN
  Monitors service health
  Gradually increases traffic

Kafka Recovery:
  Consumer group offset management
  Dead letter queue for failed messages
  Topic replication

Version Upgrades

Spring Boot: Quarterly updates recommended
  Test in staging first
  Review breaking changes
  Update dependent libraries

Java: Annual LTS updates
  Security patches regularly
  Run JDK security checklist

Dependencies:
  mvn versions:display-dependency-updates
  Review security advisories
  Update regularly


 High-Level Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────┐
│                         Client Applications                      │
└────────────────────────────────┬────────────────────────────────┘
                                 │
                    ┌────────────▼────────────┐
                    │   API Gateway / LB      │
                    └────────────┬────────────┘
                                 │
        ┌────────────────────────┼────────────────────────┐
        │                        │                        │
    ┌───▼────────┐         ┌─────▼──────┐         ┌─────▼──────┐
    │ Payment    │         │ Payment    │         │ Payment    │
    │ Service 1  │         │ Service 2  │         │ Service N  │
    └───┬────────┘         └─────┬──────┘         └─────┬──────┘
        │                        │                        │
        └────────────────────────┼────────────────────────┘
                                 │
        ┌────────────────────────┼────────────────────────┐
        │                        │                        │
    ┌───▼──────────┐    ┌─────────▼─────────┐  ┌─────▼─────────┐
    │ MySQL RDS    │    │ Managed Kafka     │  │ Eureka Server │
    │ payment_db   │    │ payment-events    │  │ (Optional)    │
    └──────────────┘    └───────────────────┘  └───────────────┘
```

 Microservice Components

```
Payment Service
├── Controller Layer
│   └── PaymentController
│       ├── POST /payments/create
│       ├── POST /payments/capture
│       ├── GET /payments/{id}
│       └── GET /payments/order/{orderId}
├── Service Layer
│   └── PayPalService
│       ├── createOrder() with @CircuitBreaker
│       ├── captureOrder() with @CircuitBreaker
│       └── Fallback methods
├── Repository Layer
│   └── PaymentRepository (JpaRepository)
│       ├── Custom finder methods
│       └── Query methods
├── Entity Layer
│   ├── PaymentEntity
│   └── PaymentStatus Enum
├── Event Layer
│   ├── PaymentEvent
│   └── PaymentEventPublisher
├── Configuration
│   ├── PayPalConfig
│   ├── KafkaConfig
│   └── OpenAPIConfig
└── Testing
    └── PayPalServiceTest
```

 Database Schema

 payments Table
```sql
CREATE TABLE payments (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    paypal_order_id VARCHAR(128) UNIQUE NOT NULL,
    amount DECIMAL(19, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    status VARCHAR(20) NOT NULL DEFAULT 'CREATED',
    payer_email VARCHAR(255),
    description VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    captured_at TIMESTAMP NULL,
    INDEX idx_paypal_order_id (paypal_order_id),
    INDEX idx_status (status),
    INDEX idx_created_at (created_at)
);
```

 payment_audit Table
```sql
CREATE TABLE payment_audit (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    payment_id BIGINT NOT NULL,
    action VARCHAR(50) NOT NULL,
    old_status VARCHAR(20),
    new_status VARCHAR(20),
    changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (payment_id) REFERENCES payments(id) ON DELETE CASCADE
);
```

 Deployment Strategies

 1. Docker Compose - Development/Testing

**Setup**: Complete stack in single command
```bash
docker-compose up -d
```

**Services**:
- MySQL 8.0
- Zookeeper
- Kafka
- Prometheus
- Grafana
- Payment Service

**Pros**: Quick setup, complete environment, easy testing
**Cons**: Not for production, limited scaling

### 2. Docker - Single Container

**Build**:
```bash
docker build -t paypal-payment-service:1.0.0 .
```

**Run**:
```bash
docker run -d \
  -e DB_HOST=mysql.example.com \
  -e PAYPAL_CLIENT_ID=your-id \
  -e PAYPAL_CLIENT_SECRET=your-secret \
  -p 8081:8081 \
  paypal-payment-service:1.0.0
```

### 3. Kubernetes - Production

**Deployment**:
```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: paypal-payment-service
  namespace: payment
spec:
  replicas: 3
  selector:
    matchLabels:
      app: paypal-payment-service
  template:
    metadata:
      labels:
        app: paypal-payment-service
    spec:
      containers:
      - name: payment-service
        image: your-registry/paypal-payment-service:1.0.0
        ports:
        - containerPort: 8081
        env:
        - name: DB_HOST
          valueFrom:
            secretKeyRef:
              name: payment-secrets
              key: db-host
        - name: PAYPAL_CLIENT_ID
          valueFrom:
            secretKeyRef:
              name: payment-secrets
              key: paypal-client-id
        resources:
          requests:
            memory: "512Mi"
            cpu: "250m"
          limits:
            memory: "1024Mi"
            cpu: "500m"
        livenessProbe:
          httpGet:
            path: /api/v1/actuator/health/liveness
            port: 8081
          initialDelaySeconds: 30
          periodSeconds: 10
        readinessProbe:
          httpGet:
            path: /api/v1/actuator/health/readiness
            port: 8081
          initialDelaySeconds: 20
          periodSeconds: 5
```

**Service**:
```yaml
apiVersion: v1
kind: Service
metadata:
  name: paypal-payment-service
  namespace: payment
spec:
  type: LoadBalancer
  ports:
  - port: 80
    targetPort: 8081
    protocol: TCP
  selector:
    app: paypal-payment-service
```

### 4. AWS ECS - Cloud-Native

**Task Definition** (snippet):
```json
{
  "family": "paypal-payment-service",
  "containerDefinitions": [
    {
      "name": "payment-service",
      "image": "123456789.dkr.ecr.us-east-1.amazonaws.com/paypal-payment-service:1.0.0",
      "portMappings": [
        {
          "containerPort": 8081,
          "protocol": "tcp"
        }
      ],
      "environment": [
        {
          "name": "DB_HOST",
          "value": "payment-db.c9akciq32.us-east-1.rds.amazonaws.com"
        }
      ],
      "secrets": [
        {
          "name": "PAYPAL_CLIENT_ID",
          "valueFrom": "arn:aws:secretsmanager:us-east-1:123456789:secret:paypal/client-id"
        }
      ],
      "logConfiguration": {
        "logDriver": "awslogs",
        "options": {
          "awslogs-group": "/ecs/payment-service",
          "awslogs-region": "us-east-1",
          "awslogs-stream-prefix": "ecs"
        }
      }
    }
  ],
  "requiresCompatibilities": ["FARGATE"],
  "cpu": "512",
  "memory": "1024",
  "networkMode": "awsvpc"
}
```

## Monitoring & Observability

### Prometheus Metrics

Key metrics to monitor:

```promql
# Request rate (requests per second)
rate(http_server_requests_seconds_count[5m])

# Error rate
rate(http_server_requests_seconds_count{status=~"5.."}[5m])

# P95 response time
histogram_quantile(0.95, http_server_requests_seconds)

# Circuit breaker state (0=CLOSED, 1=OPEN, 2=HALF_OPEN)
resilience4j_circuitbreaker_state{name="paypalService"}

# Active database connections
hikaricp_connections_active

# Kafka producer lag
kafka_producer_record_send_total
```

### Grafana Dashboards

1. **Payment Service Dashboard**
   - Transaction rate
   - Error rate
   - Response time percentiles
   - Circuit breaker status

2. **Database Dashboard**
   - Connection pool metrics
   - Query performance
   - Transaction count

3. **Kafka Dashboard**
   - Message throughput
   - Consumer lag
   - Topic metrics

## Security Best Practices

### 1. Credentials Management
```bash
# Never commit .env file with real credentials
echo ".env.local" >> .gitignore

# Use environment variables or secret managers
# AWS Secrets Manager, HashiCorp Vault, etc.
```

### 2. Database Security
```sql
-- Create limited-privilege user
CREATE USER 'payment_service'@'%' IDENTIFIED BY 'strong_password';
GRANT SELECT, INSERT, UPDATE ON payment_db.* TO 'payment_service'@'%';
FLUSH PRIVILEGES;
```

### 3. API Security (Future Enhancement)
```yaml
# Add JWT authentication
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: https://your-auth-server
```

### 4. Network Security
```yaml
# Kubernetes Network Policy
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata:
  name: payment-service-network-policy
  namespace: payment
spec:
  podSelector:
    matchLabels:
      app: paypal-payment-service
  policyTypes:
  - Ingress
  - Egress
  ingress:
  - from:
    - namespaceSelector:
        matchLabels:
          name: payment
    ports:
    - protocol: TCP
      port: 8081
  egress:
  - to:
    - namespaceSelector: {}
    ports:
    - protocol: TCP
      port: 3306
    - protocol: TCP
      port: 9092
```

## Scaling & Performance

### Horizontal Scaling
- Load balance across multiple instances
- Stateless design enables easy scaling
- Database connection pooling (HikariCP)

### Vertical Scaling
```yaml
# Kubernetes resources
resources:
  requests:
    memory: "512Mi"
    cpu: "250m"
  limits:
    memory: "2048Mi"
    cpu: "1000m"
```

### Caching Strategy
```java
@Cacheable(value = "payments", key = "#paypalOrderId")
public PaymentResponse getPaymentByPaypalOrderId(String paypalOrderId) {
    // ...
}
```

## Disaster Recovery

### Database Backup
```bash
# Automated daily backups
# AWS RDS: Automated backups with 35-day retention
# Local backup command:
mysqldump -h localhost -u root -p payment_db | gzip > backup.sql.gz
```

### Circuit Breaker Recovery
- Automatic transition from OPEN → HALF_OPEN
- Gradual traffic increase during recovery
- Configurable wait duration

### Kafka Consumer Group Recovery
- Automatic offset management
- Consumer lag monitoring
- Dead letter queue for failed messages

## Cost Optimization

### 1. Resource Right-Sizing
```yaml
# Monitor actual usage and adjust
resources:
  requests:
    memory: "256Mi"  # Reduced from 512Mi
    cpu: "100m"      # Reduced from 250m
```

### 2. Reserved Instances (AWS)
- 1-year or 3-year commitments
- Significant cost savings
- For predictable workloads

### 3. Spot Instances (AWS)
- 70% discount for temporary workloads
- Suitable for testing/staging environments

## Maintenance & Updates

### Spring Boot Upgrade Path
```xml
<!-- Current: 3.2.0 -->
<version>3.2.0</version>

<!-- Future: 3.3.x, 4.x -->
<!-- Plan upgrade quarterly -->
```

### Security Updates
- Monitor Spring Security bulletins
- Update dependencies regularly
- Run: `mvn versions:display-dependency-updates`

### Database Migration
```sql
-- Use Flyway or Liquibase for version control
-- Stored in: db/migration/V1__create_payments_table.sql
```

## Troubleshooting Guide

### High Memory Usage
```bash
# Check heap dump
jmap -dump:live,format=b,file=heap.bin <pid>

# Analyze with Eclipse MAT or jhat
```

### High CPU Usage
```bash
# Profile with JFR (Java Flight Recorder)
jcmd <pid> JFR.start name=myrecording
jcmd <pid> JFR.dump name=myrecording filename=recording.jfr
```

### Database Lock Issues
```sql
-- Find blocking queries
SHOW PROCESSLIST;
-- Kill blocking query
KILL QUERY <process_id>;
```

## Support & Documentation

- **PayPal Documentation**: https://developer.paypal.com
- **Spring Boot Docs**: https://spring.io/projects/spring-boot
- **Kubernetes Docs**: https://kubernetes.io/docs
- **Prometheus Docs**: https://prometheus.io/docs

---

**Last Updated**: August 2026 
**Status**: Production Ready
