package com.beloboki.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentSumResponse(
        BigDecimal totalSum,
        LocalDateTime startDate,
        LocalDateTime endDate,
        Long userId
) {}
