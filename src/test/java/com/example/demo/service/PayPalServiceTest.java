package com.example.demo.service;

import com.example.demo.config.PayPalConfig;
import com.example.demo.dto.PaymentRequest;
import com.example.demo.dto.PaymentResponse;
import com.example.demo.entity.PaymentEntity;
import com.example.demo.event.PaymentEventPublisher;
import com.example.demo.repository.PaymentRepository;
import com.paypal.http.HttpClient;
import com.paypal.http.HttpResponse;
import com.paypal.orders.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * PayPalServiceTest - Unit tests for PayPalService
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PayPalService Tests")
class PayPalServiceTest {

    @Mock
    private HttpClient paypalHttpClient;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentEventPublisher eventPublisher;

    @Mock
    private PayPalConfig.PayPalProperties paypalProperties;

    @InjectMocks
    private PayPalService payPalService;

    private PaymentRequest paymentRequest;
    private PaymentEntity paymentEntity;
    private Order mockOrder;

    @BeforeEach
    void setUp() {
        // Initialize test data
        paymentRequest = new PaymentRequest();
        paymentRequest.setAmount(new BigDecimal("99.99"));
        paymentRequest.setCurrency("USD");
        paymentRequest.setDescription("Test Payment");
        paymentRequest.setPayerEmail("test@example.com");
        paymentRequest.setSuccessUrl("http://localhost:8081/api/v1/payments/success");
        paymentRequest.setCancelUrl("http://localhost:8081/api/v1/payments/cancel");

        paymentEntity = new PaymentEntity();
        paymentEntity.setId(1L);
        paymentEntity.setPaypalOrderId("3LC50953469728723");
        paymentEntity.setAmount(new BigDecimal("99.99"));
        paymentEntity.setCurrency("USD");
        paymentEntity.setStatus(PaymentEntity.PaymentStatus.CREATED);
        paymentEntity.setPayerEmail("test@example.com");
        paymentEntity.setCreatedAt(LocalDateTime.now());
        paymentEntity.setUpdatedAt(LocalDateTime.now());

        // Mock PayPal properties
        when(paypalProperties.getCancelUrl()).thenReturn("http://localhost:8081/api/v1/payments/cancel");
        when(paypalProperties.getReturnUrl()).thenReturn("http://localhost:8081/api/v1/payments/success");
    }

    @Test
    @DisplayName("Should successfully create a PayPal order")
    void testCreateOrderSuccess() throws IOException {
        // Arrange
        mockOrder = new Order();
        mockOrder.id("3LC50953469728723");
        mockOrder.status("CREATED");
        
        LinkDescription approvalLink = new LinkDescription();
        approvalLink.rel("approve");
        approvalLink.href("https://www.sandbox.paypal.com/checkoutnow?token=3LC50953469728723");
        
        List<LinkDescription> links = new ArrayList<>();
        links.add(approvalLink);
        mockOrder.links(links);

        HttpResponse<Order> mockResponse = new HttpResponse<>(mockOrder, HttpStatus.CREATED.value());

        when(paypalHttpClient.execute(any(OrdersCreateRequest.class)))
            .thenReturn(mockResponse);
        when(paymentRepository.save(any(PaymentEntity.class)))
            .thenReturn(paymentEntity);
        doNothing().when(eventPublisher).publishPaymentCreatedEvent(
            anyLong(), anyString(), any(BigDecimal.class), anyString(), anyString());

        // Act
        PaymentResponse response = payPalService.createOrder(paymentRequest);

        // Assert
        assertNotNull(response);
        assertEquals("3LC50953469728723", response.getPaypalOrderId());
        assertEquals(new BigDecimal("99.99"), response.getAmount());
        assertEquals("USD", response.getCurrency());
        assertEquals("CREATED", response.getStatus());
        assertNotNull(response.getApprovalUrl());
        assertTrue(response.getApprovalUrl().contains("3LC50953469728723"));

        // Verify interactions
        verify(paypalHttpClient, times(1)).execute(any(OrdersCreateRequest.class));
        verify(paymentRepository, times(1)).save(any(PaymentEntity.class));
        verify(eventPublisher, times(1)).publishPaymentCreatedEvent(
            eq(1L), eq("3LC50953469728723"), eq(new BigDecimal("99.99")), eq("USD"), eq("test@example.com"));
    }

    @Test
    @DisplayName("Should handle PayPal API exception during order creation")
    void testCreateOrderApiException() throws IOException {
        // Arrange
        when(paypalHttpClient.execute(any(OrdersCreateRequest.class)))
            .thenThrow(new IOException("PayPal API connection failed"));

        // Act & Assert
        assertThrows(RuntimeException.class, () -> payPalService.createOrder(paymentRequest));

        // Verify interactions
        verify(paypalHttpClient, times(1)).execute(any(OrdersCreateRequest.class));
        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should successfully capture a PayPal order")
    void testCaptureOrderSuccess() throws IOException {
        // Arrange
        Order capturedOrder = new Order();
        capturedOrder.id("3LC50953469728723");
        capturedOrder.status("COMPLETED");

        HttpResponse<Order> mockResponse = new HttpResponse<>(capturedOrder, HttpStatus.OK.value());

        when(paymentRepository.findByPaypalOrderId("3LC50953469728723"))
            .thenReturn(Optional.of(paymentEntity));
        when(paypalHttpClient.execute(any(OrdersCaptureRequest.class)))
            .thenReturn(mockResponse);
        when(paymentRepository.save(any(PaymentEntity.class)))
            .thenReturn(paymentEntity);
        doNothing().when(eventPublisher).publishPaymentCapturedEvent(anyLong(), anyString());

        // Act
        PaymentResponse response = payPalService.captureOrder("3LC50953469728723");

        // Assert
        assertNotNull(response);
        assertEquals("3LC50953469728723", response.getPaypalOrderId());
        assertNotNull(response.getCapturedAt());

        // Verify interactions
        verify(paymentRepository, times(1)).findByPaypalOrderId("3LC50953469728723");
        verify(paypalHttpClient, times(1)).execute(any(OrdersCaptureRequest.class));
        verify(paymentRepository, times(1)).save(any(PaymentEntity.class));
        verify(eventPublisher, times(1)).publishPaymentCapturedEvent(eq(1L), eq("3LC50953469728723"));
    }

    @Test
    @DisplayName("Should throw exception when capturing non-existent order")
    void testCaptureOrderNotFound() {
        // Arrange
        when(paymentRepository.findByPaypalOrderId("INVALID_ID"))
            .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(RuntimeException.class, () -> payPalService.captureOrder("INVALID_ID"));

        // Verify interactions
        verify(paymentRepository, times(1)).findByPaypalOrderId("INVALID_ID");
        verify(paypalHttpClient, never()).execute(any());
    }

    @Test
    @DisplayName("Should handle PayPal API error during capture")
    void testCaptureOrderApiError() throws IOException {
        // Arrange
        when(paymentRepository.findByPaypalOrderId("3LC50953469728723"))
            .thenReturn(Optional.of(paymentEntity));
        when(paypalHttpClient.execute(any(OrdersCaptureRequest.class)))
            .thenThrow(new IOException("PayPal capture API failed"));

        // Act & Assert
        assertThrows(RuntimeException.class, () -> payPalService.captureOrder("3LC50953469728723"));

        // Verify interactions
        verify(paypalHttpClient, times(1)).execute(any(OrdersCaptureRequest.class));
    }

    @Test
    @DisplayName("Should return payment fallback on circuit breaker failure")
    void testPaymentFallback() {
        // Act
        Exception exception = new RuntimeException("Circuit breaker open");
        PaymentResponse response = payPalService.paymentFallback(exception);

        // Assert
        assertNotNull(response);
        assertEquals("FAILED", response.getStatus());
        assertNotNull(response.getErrorMessage());
        assertTrue(response.getErrorMessage().contains("temporarily unavailable"));
    }

    @Test
    @DisplayName("Should retrieve payment by PayPal Order ID")
    void testGetPaymentByPaypalOrderId() {
        // Arrange
        when(paymentRepository.findByPaypalOrderId("3LC50953469728723"))
            .thenReturn(Optional.of(paymentEntity));

        // Act
        PaymentResponse response = payPalService.getPaymentByPaypalOrderId("3LC50953469728723");

        // Assert
        assertNotNull(response);
        assertEquals("3LC50953469728723", response.getPaypalOrderId());
        assertEquals(new BigDecimal("99.99"), response.getAmount());

        // Verify interactions
        verify(paymentRepository, times(1)).findByPaypalOrderId("3LC50953469728723");
    }

    @Test
    @DisplayName("Should throw exception when PayPal Order ID not found")
    void testGetPaymentByPaypalOrderIdNotFound() {
        // Arrange
        when(paymentRepository.findByPaypalOrderId("INVALID_ID"))
            .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(RuntimeException.class, () -> payPalService.getPaymentByPaypalOrderId("INVALID_ID"));

        // Verify interactions
        verify(paymentRepository, times(1)).findByPaypalOrderId("INVALID_ID");
    }

    @Test
    @DisplayName("Should retrieve payment by payment ID")
    void testGetPaymentById() {
        // Arrange
        when(paymentRepository.findById(1L))
            .thenReturn(Optional.of(paymentEntity));

        // Act
        PaymentResponse response = payPalService.getPaymentById(1L);

        // Assert
        assertNotNull(response);
        assertEquals(1L, response.getId());
        assertEquals("3LC50953469728723", response.getPaypalOrderId());

        // Verify interactions
        verify(paymentRepository, times(1)).findById(1L);
    }

    @Test
    @DisplayName("Should throw exception when payment ID not found")
    void testGetPaymentByIdNotFound() {
        // Arrange
        when(paymentRepository.findById(999L))
            .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(RuntimeException.class, () -> payPalService.getPaymentById(999L));

        // Verify interactions
        verify(paymentRepository, times(1)).findById(999L);
    }

    @Test
    @DisplayName("Should validate payment request amount")
    void testCreateOrderWithInvalidAmount() {
        // Arrange
        paymentRequest.setAmount(BigDecimal.ZERO);

        // Act & Assert - This will be caught by controller validation
        // but service should also handle it
        assertThrows(Exception.class, () -> payPalService.createOrder(paymentRequest));
    }

    @Test
    @DisplayName("Should handle null payment request fields")
    void testCreateOrderWithNullFields() {
        // Arrange
        PaymentRequest invalidRequest = new PaymentRequest();
        invalidRequest.setAmount(null);
        invalidRequest.setCurrency(null);

        // Act & Assert
        assertThrows(Exception.class, () -> payPalService.createOrder(invalidRequest));
    }
}
