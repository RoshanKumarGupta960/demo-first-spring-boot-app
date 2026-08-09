package com.example.demo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * PaymentResponse - Response with payment details
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Payment response")
public class PaymentResponse {

    @Schema(description = "Payment database ID", example = "1")
    private Long id;

    @Schema(description = "PayPal Order ID", example = "3LC50953469728723")
    private String paypalOrderId;

    @Schema(description = "Payment amount", example = "99.99")
    private BigDecimal amount;

    @Schema(description = "Currency code", example = "USD")
    private String currency;

    @Schema(description = "Payment status", example = "CREATED", allowableValues = {"CREATED", "APPROVED", "CAPTURED", "FAILED", "CANCELLED", "REFUNDED"})
    private String status;

    @Schema(description = "Payer email", example = "payer@example.com")
    private String payerEmail;

    @Schema(description = "Payment description")
    private String description;

    @Schema(description = "Approval URL for PayPal redirect")
    private String approvalUrl;

    @Schema(description = "Timestamp when payment was created")
    private LocalDateTime createdAt;

    @Schema(description = "Timestamp when payment was last updated")
    private LocalDateTime updatedAt;

    @Schema(description = "Timestamp when payment was captured")
    private LocalDateTime capturedAt;

    @Schema(description = "Error message if payment failed")
    private String errorMessage;
}
