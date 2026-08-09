package com.example.demo.event;

import com.example.demo.config.KafkaConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

/**
 * PaymentEventPublisher - Publishes payment events to Kafka
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class PaymentEventPublisher {

    private final KafkaTemplate<String, PaymentEvent> kafkaTemplate;

    public void publishPaymentEvent(PaymentEvent event) {
        try {
            log.info("Publishing payment event: eventId={}, type={}, paypalOrderId={}", 
                event.getEventId(), event.getEventType(), event.getPaypalOrderId());

            Message<PaymentEvent> message = MessageBuilder
                .withPayload(event)
                .setHeader(KafkaHeaders.TOPIC, KafkaConfig.PAYMENT_EVENTS_TOPIC)
                .setHeader(KafkaHeaders.MESSAGE_KEY, event.getPaypalOrderId())
                .setHeader("eventType", event.getEventType().toString())
                .setHeader("paymentId", event.getPaymentId().toString())
                .build();

            kafkaTemplate.send(message);
            
            log.info("Payment event published successfully: eventId={}", event.getEventId());
        } catch (Exception e) {
            log.error("Failed to publish payment event: eventId={}, error={}", 
                event.getEventId(), e.getMessage(), e);
            throw new RuntimeException("Failed to publish payment event", e);
        }
    }

    /**
     * Publishes a payment creation event
     */
    public void publishPaymentCreatedEvent(Long paymentId, String paypalOrderId, 
                                          java.math.BigDecimal amount, String currency, String payerEmail) {
        PaymentEvent event = PaymentEvent.of(
            PaymentEvent.EventType.PAYMENT_CREATED,
            paymentId,
            paypalOrderId,
            amount,
            currency,
            "CREATED",
            payerEmail
        );
        publishPaymentEvent(event);
    }

    /**
     * Publishes a payment approved event
     */
    public void publishPaymentApprovedEvent(Long paymentId, String paypalOrderId) {
        PaymentEvent event = PaymentEvent.builder()
            .eventId(java.util.UUID.randomUUID().toString())
            .eventType(PaymentEvent.EventType.PAYMENT_APPROVED)
            .paymentId(paymentId)
            .paypalOrderId(paypalOrderId)
            .status("APPROVED")
            .timestamp(java.time.LocalDateTime.now())
            .build();
        publishPaymentEvent(event);
    }

    /**
     * Publishes a payment captured event
     */
    public void publishPaymentCapturedEvent(Long paymentId, String paypalOrderId) {
        PaymentEvent event = PaymentEvent.builder()
            .eventId(java.util.UUID.randomUUID().toString())
            .eventType(PaymentEvent.EventType.PAYMENT_CAPTURED)
            .paymentId(paymentId)
            .paypalOrderId(paypalOrderId)
            .status("CAPTURED")
            .timestamp(java.time.LocalDateTime.now())
            .build();
        publishPaymentEvent(event);
    }

    /**
     * Publishes a payment failed event
     */
    public void publishPaymentFailedEvent(Long paymentId, String paypalOrderId, 
                                         String errorMessage, String errorCode) {
        PaymentEvent event = PaymentEvent.builder()
            .eventId(java.util.UUID.randomUUID().toString())
            .eventType(PaymentEvent.EventType.PAYMENT_FAILED)
            .paymentId(paymentId)
            .paypalOrderId(paypalOrderId)
            .status("FAILED")
            .errorMessage(errorMessage)
            .errorCode(errorCode)
            .timestamp(java.time.LocalDateTime.now())
            .build();
        publishPaymentEvent(event);
    }
}
