package com.beloboki.service;

import com.beloboki.client.RandomNumberClient;
import com.beloboki.config.CurrentUser;
import com.beloboki.dao.PaymentDAO;
import com.beloboki.dto.PaymentRequest;
import com.beloboki.dto.PaymentResponse;
import com.beloboki.dto.PaymentSumResponse;
import com.beloboki.exception.PaymentNotFoundException;
import com.beloboki.kafka.event.PaymentEvent;
import com.beloboki.kafka.producer.PaymentKafkaProducer;
import com.beloboki.mapper.PaymentMapper;
import com.beloboki.model.Payment;
import com.beloboki.model.PaymentStatus;
import com.beloboki.model.Role;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final PaymentDAO paymentDAO;
    private final PaymentMapper paymentMapper;
    private final RandomNumberClient randomNumberClient;
    private final PaymentKafkaProducer kafkaProducer;

    public PaymentResponse createPayment(PaymentRequest request, CurrentUser currentUser) {
        log.info("Processing payment for orderId: {}, userId: {}", request.orderId(), currentUser.userId());

        int randomNumber = randomNumberClient.fetchRandomNumber();
        PaymentStatus status = (randomNumber % 2 == 0) ? PaymentStatus.SUCCESS : PaymentStatus.FAILED;
        log.info("Random number generated: {}, determined payment status: {}", randomNumber, status);

        Payment payment = paymentMapper.toEntity(request);
        payment.setUserId(currentUser.userId());
        payment.setStatus(status);
        payment.setTimestamp(LocalDateTime.now());

        Payment savedPayment = paymentDAO.save(payment);
        log.info("Payment saved successfully with ID: {}", savedPayment.getId());

        PaymentEvent event = new PaymentEvent(
                "CREATE_PAYMENT",
                savedPayment.getId(),
                savedPayment.getOrderId(),
                savedPayment.getUserId(),
                savedPayment.getStatus(),
                savedPayment.getPaymentAmount(),
                savedPayment.getTimestamp()
        );
        kafkaProducer.sendPaymentEvent(event);

        return paymentMapper.toResponse(savedPayment);
    }

    public PaymentResponse getPaymentById(String id, CurrentUser currentUser) {
        Payment payment = paymentDAO.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found with id: " + id));

        validate(currentUser.userId(), payment.getUserId(), currentUser.role());
        return paymentMapper.toResponse(payment);
    }

    public List<PaymentResponse> getPayments(Long userId, Long orderId, PaymentStatus status, CurrentUser currentUser) {
        Long targetUserId = userId;
        if (!Objects.equals(currentUser.role(), String.valueOf(Role.ADMIN))) {
            targetUserId = currentUser.userId();
        }

        List<Payment> payments = paymentDAO.findByCriteria(targetUserId, orderId, status);
        return paymentMapper.toResponseList(payments);
    }

    public PaymentSumResponse getTotalSumForCurrentUser(LocalDateTime startDate, LocalDateTime endDate, CurrentUser currentUser) {
        BigDecimal totalSum = paymentDAO.getTotalSumByUserIdAndDateRange(currentUser.userId(), startDate, endDate);
        return new PaymentSumResponse(totalSum, startDate, endDate, currentUser.userId());
    }

    public PaymentSumResponse getTotalSumForAllUsers(LocalDateTime startDate, LocalDateTime endDate, CurrentUser currentUser) {
        if (!Objects.equals(currentUser.role(), String.valueOf(Role.ADMIN))) {
            throw new AuthorizationDeniedException("Access denied");
        }
        BigDecimal totalSum = paymentDAO.getTotalSumByDateRange(startDate, endDate);
        return new PaymentSumResponse(totalSum, startDate, endDate, null);
    }

    private void validate(Long currentUserId, Long targetUserId, String role) {
        if (!Objects.equals(currentUserId, targetUserId)
                && (!Objects.equals(role, String.valueOf(Role.ADMIN)))) {
            throw new AuthorizationDeniedException("Access denied");
        }
    }
}

