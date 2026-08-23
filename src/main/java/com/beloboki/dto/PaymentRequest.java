package com.beloboki.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record PaymentRequest(
        @NotNull(message = "Order ID cannot be null")
        @Positive(message = "Order ID must be positive")
        Long orderId,

        @NotNull(message = "Payment amount cannot be null")
        @Positive(message = "Payment amount must be positive")
        BigDecimal paymentAmount
) {}
