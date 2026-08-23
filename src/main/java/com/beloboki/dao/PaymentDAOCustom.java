package com.beloboki.dao;

import com.beloboki.model.Payment;
import com.beloboki.model.PaymentStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface PaymentDAOCustom {

    List<Payment> findByCriteria(Long userId, Long orderId, PaymentStatus status);

    BigDecimal getTotalSumByUserIdAndDateRange(Long userId, LocalDateTime startDate, LocalDateTime endDate);

    BigDecimal getTotalSumByDateRange(LocalDateTime startDate, LocalDateTime endDate);
}
