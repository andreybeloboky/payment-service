package com.beloboki.dao;

import com.beloboki.model.Payment;
import com.beloboki.model.PaymentStatus;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PaymentDAO extends MongoRepository<Payment, String>, PaymentDAOCustom {
    List<Payment> findByUserId(Long userId);

    List<Payment> findByOrderId(Long orderId);

    List<Payment> findByStatus(PaymentStatus status);

    List<Payment> findByUserIdOrOrderIdOrStatus(Long userId, Long orderId, PaymentStatus status);
}
