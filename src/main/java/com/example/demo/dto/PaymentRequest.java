package com.example.demo.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * PaymentRequest - Request to create a payment
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Payment creation request")
public class PaymentRequest {

    @Schema(description = "Amount", example = "99.99")
    private BigDecimal amount;

    @Schema(description = "Currency code", example = "USD")
    private String currency;

    @Schema(description = "Payment description", example = "Product purchase", required = false)
    private String description;

    @Schema(description = "Payer email address", example = "payer@example.com", required = false)
    private String payerEmail;

    @Schema(description = "Successful return URL", example = "https://example.com/success", required = false)
    private String successUrl;

    @Schema(description = "Payment cancellation URL", example = "https://example.com/cancel", required = false)
    private String cancelUrl;
}
