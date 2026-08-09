-- PayPal Payment Service Database Initialization Script
-- This script creates the necessary tables and configurations for the payment service

-- Create payment_db database if not exists
CREATE DATABASE IF NOT EXISTS payment_db;
USE payment_db;

-- Create payments table
CREATE TABLE IF NOT EXISTS payments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 'Unique payment identifier',
    paypal_order_id VARCHAR(128) NOT NULL UNIQUE COMMENT 'PayPal Order ID',
    amount DECIMAL(19, 2) NOT NULL COMMENT 'Payment amount',
    currency VARCHAR(3) NOT NULL DEFAULT 'USD' COMMENT 'ISO 4217 currency code',
    status VARCHAR(20) NOT NULL DEFAULT 'CREATED' COMMENT 'Payment status',
    payer_email VARCHAR(255) COMMENT 'Email of the payer',
    description VARCHAR(500) COMMENT 'Payment description',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Payment creation timestamp',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Last update timestamp',
    captured_at TIMESTAMP NULL COMMENT 'Payment capture timestamp',
    
    INDEX idx_paypal_order_id (paypal_order_id),
    INDEX idx_status (status),
    INDEX idx_created_at (created_at),
    INDEX idx_payer_email (payer_email),
    INDEX idx_status_created (status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Payment transactions table';

-- Create payment_audit table for audit logging
CREATE TABLE IF NOT EXISTS payment_audit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 'Audit record ID',
    payment_id BIGINT NOT NULL COMMENT 'Related payment ID',
    action VARCHAR(50) NOT NULL COMMENT 'Audit action (CREATE, UPDATE, DELETE)',
    old_status VARCHAR(20) COMMENT 'Previous payment status',
    new_status VARCHAR(20) COMMENT 'New payment status',
    change_reason VARCHAR(500) COMMENT 'Reason for the change',
    changed_by VARCHAR(255) DEFAULT 'SYSTEM' COMMENT 'User or system that made the change',
    changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Timestamp of the change',
    
    FOREIGN KEY (payment_id) REFERENCES payments(id) ON DELETE CASCADE,
    INDEX idx_payment_id (payment_id),
    INDEX idx_changed_at (changed_at),
    INDEX idx_action (action)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Payment audit trail';

-- Create payment_retry table for tracking retry attempts
CREATE TABLE IF NOT EXISTS payment_retry (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 'Retry record ID',
    payment_id BIGINT NOT NULL COMMENT 'Related payment ID',
    paypal_order_id VARCHAR(128) NOT NULL COMMENT 'PayPal Order ID',
    attempt_number INT NOT NULL COMMENT 'Retry attempt number',
    status VARCHAR(20) NOT NULL COMMENT 'Retry attempt status',
    error_message VARCHAR(1000) COMMENT 'Error message from failed attempt',
    error_code VARCHAR(50) COMMENT 'PayPal error code',
    attempted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Retry attempt timestamp',
    next_retry_at TIMESTAMP NULL COMMENT 'Scheduled next retry time',
    
    FOREIGN KEY (payment_id) REFERENCES payments(id) ON DELETE CASCADE,
    INDEX idx_payment_id (payment_id),
    INDEX idx_paypal_order_id (paypal_order_id),
    INDEX idx_attempted_at (attempted_at),
    INDEX idx_next_retry_at (next_retry_at),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Payment retry attempts tracking';

-- Create payment_webhook_events table for tracking webhook events
CREATE TABLE IF NOT EXISTS payment_webhook_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 'Webhook event record ID',
    payment_id BIGINT NOT NULL COMMENT 'Related payment ID',
    event_id VARCHAR(128) NOT NULL UNIQUE COMMENT 'Webhook event ID from PayPal',
    event_type VARCHAR(100) NOT NULL COMMENT 'PayPal webhook event type',
    payload JSON COMMENT 'Complete webhook payload',
    processing_status VARCHAR(50) NOT NULL DEFAULT 'PENDING' COMMENT 'Processing status',
    processed_at TIMESTAMP NULL COMMENT 'Timestamp when webhook was processed',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Webhook received timestamp',
    
    FOREIGN KEY (payment_id) REFERENCES payments(id) ON DELETE CASCADE,
    INDEX idx_payment_id (payment_id),
    INDEX idx_event_id (event_id),
    INDEX idx_event_type (event_type),
    INDEX idx_processing_status (processing_status),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='PayPal webhook events';

-- Create stored procedures for common operations

-- Procedure to get payment summary statistics
DELIMITER //
CREATE PROCEDURE sp_get_payment_statistics(
    IN p_start_date DATETIME,
    IN p_end_date DATETIME,
    IN p_currency VARCHAR(3)
)
BEGIN
    SELECT 
        status,
        currency,
        COUNT(*) as transaction_count,
        SUM(amount) as total_amount,
        AVG(amount) as average_amount,
        MIN(amount) as min_amount,
        MAX(amount) as max_amount,
        DATE(created_at) as transaction_date
    FROM payments
    WHERE created_at BETWEEN p_start_date AND p_end_date
    AND (p_currency IS NULL OR currency = p_currency)
    GROUP BY status, currency, DATE(created_at)
    ORDER BY transaction_date DESC, status;
END //
DELIMITER ;

-- Procedure to get daily payment summary
DELIMITER //
CREATE PROCEDURE sp_get_daily_summary(
    IN p_date DATE
)
BEGIN
    SELECT 
        DATE(created_at) as date,
        COUNT(*) as total_transactions,
        SUM(CASE WHEN status = 'CAPTURED' THEN 1 ELSE 0 END) as captured_count,
        SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) as failed_count,
        SUM(CASE WHEN status = 'CAPTURED' THEN amount ELSE 0 END) as captured_amount,
        SUM(CASE WHEN status = 'FAILED' THEN amount ELSE 0 END) as failed_amount
    FROM payments
    WHERE DATE(created_at) = p_date
    GROUP BY DATE(created_at);
END //
DELIMITER ;

-- Create indexes for better query performance
CREATE INDEX idx_payment_status_date ON payments(status, created_at DESC);
CREATE INDEX idx_payment_amount_date ON payments(amount, created_at DESC);
CREATE INDEX idx_payment_currency_date ON payments(currency, created_at DESC);

-- Create views for common queries

-- View for active (non-captured) payments
CREATE VIEW v_active_payments AS
SELECT 
    id,
    paypal_order_id,
    amount,
    currency,
    status,
    payer_email,
    created_at,
    updated_at,
    DATEDIFF(NOW(), created_at) as days_pending
FROM payments
WHERE status IN ('CREATED', 'APPROVED')
ORDER BY created_at;

-- View for payment statistics
CREATE VIEW v_payment_stats AS
SELECT 
    DATE(created_at) as date,
    status,
    currency,
    COUNT(*) as count,
    SUM(amount) as total_amount,
    AVG(amount) as avg_amount
FROM payments
GROUP BY DATE(created_at), status, currency
ORDER BY date DESC;

-- Grant permissions
-- GRANT ALL PRIVILEGES ON payment_db.* TO 'payment_user'@'%';
-- FLUSH PRIVILEGES;

-- Verify tables creation
SELECT table_name, table_type, table_rows, table_collation
FROM information_schema.TABLES
WHERE table_schema = 'payment_db';
