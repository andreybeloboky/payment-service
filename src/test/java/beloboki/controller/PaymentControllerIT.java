package beloboki.controller;

import com.beloboki.dto.PaymentRequest;
import com.beloboki.model.Payment;
import com.beloboki.model.PaymentStatus;
import com.github.tomakehurst.wiremock.client.WireMock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentControllerIT extends AbstractIT {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void createPayment_whenEvenNumber_shouldCreateSuccessfulPayment() {
        wireMockServer.stubFor(WireMock.get("/random")
                .willReturn(WireMock.aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("[42]")));

        String token = generateToken(10L, "testuser", "USER");
        PaymentRequest request = new PaymentRequest(100L, new BigDecimal("250.00"));

        webTestClient.post()
                .uri("/api/payments")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.id").isNotEmpty()
                .jsonPath("$.orderId").isEqualTo(100)
                .jsonPath("$.userId").isEqualTo(10)
                .jsonPath("$.status").isEqualTo("SUCCESS")
                .jsonPath("$.paymentAmount").isEqualTo(250.00);

        assertThat(paymentDAO.findAll()).hasSize(1);
    }

    @Test
    void createPayment_whenOddNumber_shouldCreateFailedPayment() {
        wireMockServer.stubFor(WireMock.get("/random")
                .willReturn(WireMock.aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("[17]")));

        String token = generateToken(10L, "testuser", "USER");
        PaymentRequest request = new PaymentRequest(101L, new BigDecimal("99.50"));

        webTestClient.post()
                .uri("/api/payments")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.status").isEqualTo("FAILED")
                .jsonPath("$.orderId").isEqualTo(101);

        assertThat(paymentDAO.findAll()).hasSize(1);
    }

    @Test
    void getPaymentById_whenOwner_shouldReturnPayment() {
        Payment saved = paymentDAO.save(Payment.builder()
                .orderId(50L)
                .userId(10L)
                .status(PaymentStatus.SUCCESS)
                .paymentAmount(new BigDecimal("120.00"))
                .timestamp(LocalDateTime.now())
                .build());

        String token = generateToken(10L, "testuser", "USER");

        webTestClient.get()
                .uri("/api/payments/" + saved.getId())
                .header("Authorization", "Bearer " + token)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(saved.getId())
                .jsonPath("$.orderId").isEqualTo(50)
                .jsonPath("$.paymentAmount").isEqualTo(120.00);
    }

    @Test
    void getPaymentById_whenNotOwner_shouldReturn403() {
        Payment saved = paymentDAO.save(Payment.builder()
                .orderId(50L)
                .userId(10L)
                .status(PaymentStatus.SUCCESS)
                .paymentAmount(new BigDecimal("120.00"))
                .timestamp(LocalDateTime.now())
                .build());

        String token = generateToken(20L, "otheruser", "USER");

        webTestClient.get()
                .uri("/api/payments/" + saved.getId())
                .header("Authorization", "Bearer " + token)
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void getTotalSumForCurrentUser_shouldReturnSum() {
        paymentDAO.save(Payment.builder()
                .orderId(1L)
                .userId(10L)
                .status(PaymentStatus.SUCCESS)
                .paymentAmount(new BigDecimal("100.00"))
                .timestamp(LocalDateTime.now())
                .build());

        paymentDAO.save(Payment.builder()
                .orderId(2L)
                .userId(10L)
                .status(PaymentStatus.SUCCESS)
                .paymentAmount(new BigDecimal("50.00"))
                .timestamp(LocalDateTime.now())
                .build());

        String token = generateToken(10L, "testuser", "USER");

        webTestClient.get()
                .uri("/api/payments/sum")
                .header("Authorization", "Bearer " + token)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.totalSum").isEqualTo(150.00)
                .jsonPath("$.userId").isEqualTo(10);
    }

    @Test
    void getTotalSumForAllUsers_whenAdmin_shouldReturnTotalSum() {
        paymentDAO.save(Payment.builder()
                .orderId(1L)
                .userId(10L)
                .status(PaymentStatus.SUCCESS)
                .paymentAmount(new BigDecimal("100.00"))
                .timestamp(LocalDateTime.now())
                .build());

        paymentDAO.save(Payment.builder()
                .orderId(2L)
                .userId(20L)
                .status(PaymentStatus.SUCCESS)
                .paymentAmount(new BigDecimal("200.00"))
                .timestamp(LocalDateTime.now())
                .build());

        String token = generateToken(999L, "admin", "ADMIN");

        webTestClient.get()
                .uri("/api/payments/admin/sum")
                .header("Authorization", "Bearer " + token)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.totalSum").isEqualTo(300.00);
    }

    @Test
    void getTotalSumForAllUsers_whenUser_shouldReturn403() {
        String token = generateToken(10L, "testuser", "USER");

        webTestClient.get()
                .uri("/api/payments/admin/sum")
                .header("Authorization", "Bearer " + token)
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void createPayment_whenInvalidBody_shouldReturn400() {
        String token = generateToken(10L, "testuser", "USER");
        PaymentRequest invalidRequest = new PaymentRequest(null, new BigDecimal("-10.00"));

        webTestClient.post()
                .uri("/api/payments")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(invalidRequest)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void getPayments_whenUnauthenticated_shouldReturn401() {
        webTestClient.get()
                .uri("/api/payments")
                .exchange()
                .expectStatus().isUnauthorized();
    }
}
