package com.beloboki.controller;

import com.beloboki.config.CurrentUser;
import com.beloboki.dto.PaymentRequest;
import com.beloboki.dto.PaymentResponse;
import com.beloboki.dto.PaymentSumResponse;
import com.beloboki.model.PaymentStatus;
import com.beloboki.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Valid @RequestBody PaymentRequest request) {
        PaymentResponse response = paymentService.createPayment(request, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    @GetMapping("/{id}")
    public ResponseEntity<PaymentResponse> getPaymentById(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable String id) {
        return ResponseEntity.ok(paymentService.getPaymentById(id, currentUser));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    @GetMapping
    public ResponseEntity<List<PaymentResponse>> getPayments(
            @AuthenticationPrincipal CurrentUser currentUser,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long orderId,
            @RequestParam(required = false) PaymentStatus status) {
        return ResponseEntity.ok(paymentService.getPayments(userId, orderId, status, currentUser));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    @GetMapping("/sum")
    public ResponseEntity<PaymentSumResponse> getTotalSumForCurrentUser(
            @AuthenticationPrincipal CurrentUser currentUser,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        return ResponseEntity.ok(paymentService.getTotalSumForCurrentUser(startDate, endDate, currentUser));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/sum")
    public ResponseEntity<PaymentSumResponse> getTotalSumForAllUsers(
            @AuthenticationPrincipal CurrentUser currentUser,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        return ResponseEntity.ok(paymentService.getTotalSumForAllUsers(startDate, endDate, currentUser));
    }
}
