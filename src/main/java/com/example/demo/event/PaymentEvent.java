package com.example.demo.event;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * PaymentEvent - Domain event for payment lifecycle
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentEvent {

    public enum EventType {
        PAYMENT_CREATED,
        PAYMENT_APPROVED,
        PAYMENT_CAPTURED,
        PAYMENT_FAILED,
        PAYMENT_CANCELLED,
        PAYMENT_REFUNDED
    }

    private String eventId;
    private EventType eventType;
    private Long paymentId;
    private String paypalOrderId;
    private BigDecimal amount;
    private String currency;
    private String status;
    private String payerEmail;
    private String description;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime timestamp;
    
    private String errorMessage;
    private String errorCode;

    public static PaymentEvent of(EventType eventType, Long paymentId, String paypalOrderId, 
                                  BigDecimal amount, String currency, String status, String payerEmail) {
        return PaymentEvent.builder()
            .eventId(java.util.UUID.randomUUID().toString())
            .eventType(eventType)
            .paymentId(paymentId)
            .paypalOrderId(paypalOrderId)
            .amount(amount)
            .currency(currency)
            .status(status)
            .payerEmail(payerEmail)
            .timestamp(LocalDateTime.now())
            .build();
    }
}
