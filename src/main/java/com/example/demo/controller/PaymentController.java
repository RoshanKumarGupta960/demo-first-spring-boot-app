package com.example.demo.controller;

import com.example.demo.dto.PaymentRequest;
import com.example.demo.dto.PaymentResponse;
import com.example.demo.service.PayPalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Payment API", description = "PayPal payment integration endpoints")
@CrossOrigin(origins = "*", maxAge = 3600)
public class PaymentController {

    private final PayPalService payPalService;

    @PostMapping("/create")
    @Operation(summary = "Create payment", description = "Creates a new PayPal order")
    @ApiResponses(value = {
        @ApiResponse(
            responseCode = "201",
            description = "Payment order created successfully",
            content = @Content(schema = @Schema(implementation = PaymentResponse.class))
        ),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid payment request"
        ),
        @ApiResponse(
            responseCode = "503",
            description = "PayPal service unavailable (circuit breaker open)"
        )
    })
    public ResponseEntity<PaymentResponse> createPayment(
        @RequestBody @Parameter(description = "Payment creation request") PaymentRequest paymentRequest) {
        
        log.info("Received payment creation request: amount={}, currency={}", 
            paymentRequest.getAmount(), paymentRequest.getCurrency());

        try {
            validatePaymentRequest(paymentRequest);
            PaymentResponse response = payPalService.createOrder(paymentRequest);
            log.info("Payment created successfully: paypalOrderId={}", response.getPaypalOrderId());
            return new ResponseEntity<>(response, HttpStatus.CREATED);
        } catch (Exception e) {
            log.error("Error creating payment: {}", e.getMessage(), e);
            PaymentResponse errorResponse = PaymentResponse.builder()
                .status("FAILED")
                .errorMessage(e.getMessage())
                .build();
            return new ResponseEntity<>(errorResponse, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    public ResponseEntity<PaymentResponse> capturePayment(
        @RequestParam String token) {
        
        log.info("Received payment capture request: token={}", token);

        try {
            if (token == null || token.trim().isEmpty()) {
                return new ResponseEntity<>(
                    PaymentResponse.builder()
                        .status("FAILED")
                        .errorMessage("Token parameter is required")
                        .build(),
                    HttpStatus.BAD_REQUEST
                );
            }

            PaymentResponse response = payPalService.captureOrder(token);
            log.info("Payment captured successfully: paypalOrderId={}, status={}", token, response.getStatus());
            return new ResponseEntity<>(response, HttpStatus.OK);
        } catch (Exception e) {
            log.error("Error capturing payment: {}", e.getMessage(), e);
            PaymentResponse errorResponse = PaymentResponse.builder()
                .status("FAILED")
                .errorMessage(e.getMessage())
                .build();
            return new ResponseEntity<>(errorResponse, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @GetMapping("/order/{paypalOrderId}")
    @Operation(summary = "Get payment by PayPal Order ID")
    public ResponseEntity<PaymentResponse> getPaymentByOrderId(
        @PathVariable String paypalOrderId) {
        
        log.info("Retrieving payment: paypalOrderId={}", paypalOrderId);

        try {
            PaymentResponse response = payPalService.getPaymentByPaypalOrderId(paypalOrderId);
            return new ResponseEntity<>(response, HttpStatus.OK);
        } catch (Exception e) {
            log.error("Error retrieving payment: {}", e.getMessage(), e);
            PaymentResponse errorResponse = PaymentResponse.builder()
                .status("FAILED")
                .errorMessage(e.getMessage())
                .build();
            return new ResponseEntity<>(errorResponse, HttpStatus.NOT_FOUND);
        }
    }

    @GetMapping("/{paymentId}")
    @Operation(summary = "Get payment by ID")
    public ResponseEntity<PaymentResponse> getPaymentById(
        @PathVariable Long paymentId) {
        
        log.info("Retrieving payment: id={}", paymentId);

        try {
            PaymentResponse response = payPalService.getPaymentById(paymentId);
            return new ResponseEntity<>(response, HttpStatus.OK);
        } catch (Exception e) {
            log.error("Error retrieving payment: {}", e.getMessage(), e);
            PaymentResponse errorResponse = PaymentResponse.builder()
                .status("FAILED")
                .errorMessage(e.getMessage())
                .build();
            return new ResponseEntity<>(errorResponse, HttpStatus.NOT_FOUND);
        }
    }

    /**
     * Success callback endpoint for PayPal redirect
     *
     * @return ResponseEntity with success message
     */
    @GetMapping("/success")
    @Operation(summary = "Payment success callback", description = "Callback endpoint after successful payment approval")
    public ResponseEntity<String> paymentSuccess(
        @RequestParam(required = false) String token) {
        log.info("Payment success callback: token={}", token);
        return new ResponseEntity<>("Payment approved successfully. Token: " + token, HttpStatus.OK);
    }

    /**
     * Cancellation callback endpoint for PayPal redirect
     *
     * @return ResponseEntity with cancellation message
     */
    @GetMapping("/cancel")
    @Operation(summary = "Payment cancellation callback", description = "Callback endpoint after payment cancellation")
    public ResponseEntity<String> paymentCancel(
        @RequestParam(required = false) String token) {
        log.info("Payment cancellation callback: token={}", token);
        return new ResponseEntity<>("Payment was cancelled. Token: " + token, HttpStatus.OK);
    }

    /**
     * Health check endpoint
     *
     * @return ResponseEntity with health status
     */
    @GetMapping("/health")
    @Operation(summary = "Health check", description = "Check if payment service is running")
    public ResponseEntity<String> health() {
        return new ResponseEntity<>("Payment service is running", HttpStatus.OK);
    }

    /**
     * Validates the payment request
     *
     * @param paymentRequest the payment request to validate
     * @throws IllegalArgumentException if validation fails
     */
    private void validatePaymentRequest(PaymentRequest paymentRequest) {
        if (paymentRequest.getAmount() == null || paymentRequest.getAmount().signum() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
        if (paymentRequest.getCurrency() == null || paymentRequest.getCurrency().trim().isEmpty()) {
            throw new IllegalArgumentException("Currency is required");
        }
        if (paymentRequest.getCurrency().length() != 3) {
            throw new IllegalArgumentException("Currency must be a valid 3-letter ISO 4217 code");
        }
    }
}
