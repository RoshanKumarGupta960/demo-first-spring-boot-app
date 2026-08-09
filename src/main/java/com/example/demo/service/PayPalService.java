package com.example.demo.service;

import com.example.demo.config.PayPalConfig;
import com.example.demo.dto.PaymentRequest;
import com.example.demo.dto.PaymentResponse;
import com.example.demo.entity.PaymentEntity;
import com.example.demo.event.PaymentEventPublisher;
import com.example.demo.repository.PaymentRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paypal.http.HttpClient;
import com.paypal.http.HttpResponse;
import com.paypal.orders.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * PayPalService - Payment operations with circuit breaker resilience
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Transactional
public class PayPalService {

    private final HttpClient paypalHttpClient;
    private final PaymentRepository paymentRepository;
    private final PaymentEventPublisher eventPublisher;
    private final PayPalConfig.PayPalProperties paypalProperties;

    @CircuitBreaker(name = "paypalService", fallbackMethod = "paymentFallback")
    public PaymentResponse createOrder(PaymentRequest paymentRequest) {
        log.info("Creating PayPal order: amount={}, currency={}", 
            paymentRequest.getAmount(), paymentRequest.getCurrency());

        try {
            // Create order request
            OrderRequest orderRequest = buildOrderRequest(paymentRequest);

            // Execute PayPal API request
            OrdersCreateRequest request = new OrdersCreateRequest();
            request.header("prefer", "return=representation");
            request.body(orderRequest);

            log.debug("Sending OrdersCreateRequest to PayPal API");
            HttpResponse<Order> response = paypalHttpClient.execute(request);

            if (!isSuccessStatusCode(response.statusCode())) {
                String errorMsg = "PayPal API returned error status: " + response.statusCode();
                log.error(errorMsg);
                throw new RuntimeException(errorMsg);
            }

            Order order = response.result();
            String paypalOrderId = order.id();
            String approvalUrl = order.links().stream()
                .filter(link -> "approve".equals(link.rel()))
                .findFirst()
                .map(LinkDescription::href)
                .orElseThrow(() -> new RuntimeException("Approval URL not found in PayPal response"));

            // Save payment entity
            PaymentEntity payment = new PaymentEntity();
            payment.setPaypalOrderId(paypalOrderId);
            payment.setAmount(paymentRequest.getAmount());
            payment.setCurrency(paymentRequest.getCurrency());
            payment.setStatus(PaymentEntity.PaymentStatus.CREATED);
            payment.setPayerEmail(paymentRequest.getPayerEmail());
            payment.setDescription(paymentRequest.getDescription());

            PaymentEntity savedPayment = paymentRepository.save(payment);
            log.info("Payment entity saved: id={}, paypalOrderId={}", savedPayment.getId(), paypalOrderId);

            // Publish event
            eventPublisher.publishPaymentCreatedEvent(
                savedPayment.getId(),
                paypalOrderId,
                paymentRequest.getAmount(),
                paymentRequest.getCurrency(),
                paymentRequest.getPayerEmail()
            );

            return buildPaymentResponse(savedPayment, approvalUrl);

        } catch (IOException e) {
            log.error("IOException occurred during PayPal order creation: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to create PayPal order", e);
        } catch (Exception e) {
            log.error("Unexpected error during PayPal order creation: {}", e.getMessage(), e);
            throw new RuntimeException("Unexpected error during order creation", e);
        }
    }

    @CircuitBreaker(name = "paypalService", fallbackMethod = "paymentFallback")
    public PaymentResponse captureOrder(String paypalOrderId) {
        log.info("Capturing PayPal order: paypalOrderId={}", paypalOrderId);

        try {
            // Find payment entity
            PaymentEntity payment = paymentRepository.findByPaypalOrderId(paypalOrderId)
                .orElseThrow(() -> {
                    log.error("Payment not found for paypalOrderId={}", paypalOrderId);
                    return new RuntimeException("Payment not found");
                });

            // Execute PayPal API request
            OrdersCaptureRequest request = new OrdersCaptureRequest(paypalOrderId);
            request.header("prefer", "return=representation");

            log.debug("Sending OrdersCaptureRequest to PayPal API for order: {}", paypalOrderId);
            HttpResponse<Order> response = paypalHttpClient.execute(request);

            if (!isSuccessStatusCode(response.statusCode())) {
                String errorMsg = "PayPal API returned error status: " + response.statusCode();
                log.error(errorMsg);
                payment.setStatus(PaymentEntity.PaymentStatus.FAILED);
                paymentRepository.save(payment);
                
                eventPublisher.publishPaymentFailedEvent(
                    payment.getId(), paypalOrderId, errorMsg, String.valueOf(response.statusCode())
                );
                
                throw new RuntimeException(errorMsg);
            }

            Order order = response.result();
            String orderStatus = order.status();

            // Update payment status based on PayPal order status
            PaymentEntity.PaymentStatus paymentStatus = mapPayPalStatusToPaymentStatus(orderStatus);
            payment.setStatus(paymentStatus);
            payment.setCapturedAt(java.time.LocalDateTime.now());

            PaymentEntity updatedPayment = paymentRepository.save(payment);
            log.info("Payment captured successfully: id={}, status={}", updatedPayment.getId(), paymentStatus);

            // Publish event
            eventPublisher.publishPaymentCapturedEvent(updatedPayment.getId(), paypalOrderId);

            return buildPaymentResponse(updatedPayment, null);

        } catch (IOException e) {
            log.error("IOException occurred during PayPal order capture: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to capture PayPal order", e);
        } catch (Exception e) {
            log.error("Unexpected error during PayPal order capture: {}", e.getMessage(), e);
            throw new RuntimeException("Unexpected error during order capture", e);
        }
    }

    /**
     * Fallback method for circuit breaker
     * Returns a failed payment response when PayPal service is unavailable
     *
     * @param exception the exception that triggered the fallback
     * @return PaymentResponse with error status
     */
    public PaymentResponse paymentFallback(Exception exception) {
        log.warn("Circuit breaker fallback triggered due to: {}", exception.getMessage());
        return PaymentResponse.builder()
            .status("FAILED")
            .errorMessage("PayPal service temporarily unavailable. Please try again later.")
            .errorCode("SERVICE_UNAVAILABLE")
            .build();
    }

    private OrderRequest buildOrderRequest(PaymentRequest paymentRequest) {
        OrderRequest orderRequest = new OrderRequest();
        orderRequest.checkoutPaymentIntent("CAPTURE");

        // Set up payer
        Payer payer = new Payer();
        payer.emailAddress(paymentRequest.getPayerEmail());
        orderRequest.payer(payer);

        // Set up purchase units
        PurchaseUnitRequest purchaseUnit = new PurchaseUnitRequest();
        purchaseUnit.description(paymentRequest.getDescription());
        purchaseUnit.referenceId(java.util.UUID.randomUUID().toString());

        // Set amount
        Money amount = new Money();
        amount.currencyCode(paymentRequest.getCurrency());
        amount.value(paymentRequest.getAmount().toPlainString());

        AmountWithBreakdown amountWithBreakdown = new AmountWithBreakdown();
        amountWithBreakdown.currencyCode(paymentRequest.getCurrency());
        amountWithBreakdown.value(paymentRequest.getAmount().toPlainString());
        amountWithBreakdown.amountBreakdown(
            new AmountBreakdown().itemTotal(amount)
        );

        purchaseUnit.amount(amountWithBreakdown);

        // Add items
        Item item = new Item();
        item.name(paymentRequest.getDescription() != null ? paymentRequest.getDescription() : "Payment");
        item.quantity("1");
        item.unitAmount(amount);

        List<Item> items = new ArrayList<>();
        items.add(item);
        purchaseUnit.items(items);

        List<PurchaseUnitRequest> purchaseUnits = new ArrayList<>();
        purchaseUnits.add(purchaseUnit);
        orderRequest.purchaseUnits(purchaseUnits);

        // Set application context
        ApplicationContext applicationContext = new ApplicationContext();
        applicationContext.cancelUrl(paypalProperties.getCancelUrl());
        applicationContext.returnUrl(paypalProperties.getReturnUrl());
        orderRequest.applicationContext(applicationContext);

        return orderRequest;
    }

    private PaymentEntity.PaymentStatus mapPayPalStatusToPaymentStatus(String paypalStatus) {
        return switch (paypalStatus) {
            case "APPROVED" -> PaymentEntity.PaymentStatus.APPROVED;
            case "COMPLETED" -> PaymentEntity.PaymentStatus.CAPTURED;
            case "VOIDED", "EXPIRED" -> PaymentEntity.PaymentStatus.FAILED;
            default -> PaymentEntity.PaymentStatus.CREATED;
        };
    }

    private boolean isSuccessStatusCode(HttpStatusCode statusCode) {
        return statusCode != null && statusCode.is2xxSuccessful();
    }

    private PaymentResponse buildPaymentResponse(PaymentEntity payment, String approvalUrl) {
        return PaymentResponse.builder()
            .id(payment.getId())
            .paypalOrderId(payment.getPaypalOrderId())
            .amount(payment.getAmount())
            .currency(payment.getCurrency())
            .status(payment.getStatus().toString())
            .payerEmail(payment.getPayerEmail())
            .description(payment.getDescription())
            .approvalUrl(approvalUrl)
            .createdAt(payment.getCreatedAt())
            .updatedAt(payment.getUpdatedAt())
            .capturedAt(payment.getCapturedAt())
            .build();
    }

    public PaymentResponse getPaymentByPaypalOrderId(String paypalOrderId) {
        log.info("Retrieving payment for paypalOrderId={}", paypalOrderId);
        
        Optional<PaymentEntity> payment = paymentRepository.findByPaypalOrderId(paypalOrderId);
        if (payment.isEmpty()) {
            log.warn("Payment not found for paypalOrderId={}", paypalOrderId);
            throw new RuntimeException("Payment not found");
        }

        return buildPaymentResponse(payment.get(), null);
    }

    public PaymentResponse getPaymentById(Long paymentId) {
        log.info("Retrieving payment for id={}", paymentId);
        
        Optional<PaymentEntity> payment = paymentRepository.findById(paymentId);
        if (payment.isEmpty()) {
            log.warn("Payment not found for id={}", paymentId);
            throw new RuntimeException("Payment not found");
        }

        return buildPaymentResponse(payment.get(), null);
    }
}
