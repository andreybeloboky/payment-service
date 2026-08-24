package beloboki.service;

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
import com.beloboki.service.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authorization.AuthorizationDeniedException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentDAO paymentDAO;

    @Mock
    private RandomNumberClient randomNumberClient;

    @Mock
    private PaymentKafkaProducer kafkaProducer;

    private PaymentMapper paymentMapper;
    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        paymentMapper = Mappers.getMapper(PaymentMapper.class);
        paymentService = new PaymentService(paymentDAO, paymentMapper, randomNumberClient, kafkaProducer);
    }

    @Test
    void createPayment_whenEvenRandomNumber_shouldSetSuccessStatus() {
        CurrentUser currentUser = new CurrentUser(100L, "john", "USER");
        PaymentRequest request = new PaymentRequest(1L, new BigDecimal("150.00"));

        when(randomNumberClient.fetchRandomNumber()).thenReturn(42);
        when(paymentDAO.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment p = invocation.getArgument(0);
            p.setId("pay-123");
            return p;
        });

        PaymentResponse response = paymentService.createPayment(request, currentUser);

        assertThat(response).isNotNull();
        assertThat(response.id()).isEqualTo("pay-123");
        assertThat(response.orderId()).isEqualTo(1L);
        assertThat(response.userId()).isEqualTo(100L);
        assertThat(response.status()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(response.paymentAmount()).isEqualTo(new BigDecimal("150.00"));

        ArgumentCaptor<PaymentEvent> eventCaptor = ArgumentCaptor.forClass(PaymentEvent.class);
        verify(kafkaProducer).sendPaymentEvent(eventCaptor.capture());
        PaymentEvent sentEvent = eventCaptor.getValue();
        assertThat(sentEvent.status()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(sentEvent.orderId()).isEqualTo(1L);
    }

    @Test
    void createPayment_whenOddRandomNumber_shouldSetFailedStatus() {
        CurrentUser currentUser = new CurrentUser(100L, "john", "USER");
        PaymentRequest request = new PaymentRequest(2L, new BigDecimal("99.99"));

        when(randomNumberClient.fetchRandomNumber()).thenReturn(7);
        when(paymentDAO.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment p = invocation.getArgument(0);
            p.setId("pay-456");
            return p;
        });

        PaymentResponse response = paymentService.createPayment(request, currentUser);

        assertThat(response).isNotNull();
        assertThat(response.id()).isEqualTo("pay-456");
        assertThat(response.status()).isEqualTo(PaymentStatus.FAILED);

        ArgumentCaptor<PaymentEvent> eventCaptor = ArgumentCaptor.forClass(PaymentEvent.class);
        verify(kafkaProducer).sendPaymentEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().status()).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void getPaymentById_whenOwner_shouldReturnPayment() {
        CurrentUser currentUser = new CurrentUser(100L, "john", "USER");
        Payment payment = Payment.builder()
                .id("pay-1")
                .orderId(10L)
                .userId(100L)
                .status(PaymentStatus.SUCCESS)
                .paymentAmount(new BigDecimal("50.00"))
                .timestamp(LocalDateTime.now())
                .build();

        when(paymentDAO.findById("pay-1")).thenReturn(Optional.of(payment));

        PaymentResponse response = paymentService.getPaymentById("pay-1", currentUser);

        assertThat(response).isNotNull();
        assertThat(response.id()).isEqualTo("pay-1");
        assertThat(response.userId()).isEqualTo(100L);
    }

    @Test
    void getPaymentById_whenAdmin_shouldReturnPayment() {
        CurrentUser admin = new CurrentUser(999L, "admin", "ADMIN");
        Payment payment = Payment.builder()
                .id("pay-1")
                .orderId(10L)
                .userId(100L)
                .status(PaymentStatus.SUCCESS)
                .paymentAmount(new BigDecimal("50.00"))
                .timestamp(LocalDateTime.now())
                .build();

        when(paymentDAO.findById("pay-1")).thenReturn(Optional.of(payment));

        PaymentResponse response = paymentService.getPaymentById("pay-1", admin);

        assertThat(response).isNotNull();
        assertThat(response.id()).isEqualTo("pay-1");
    }

    @Test
    void getPaymentById_whenNotFound_shouldThrowException() {
        CurrentUser currentUser = new CurrentUser(100L, "john", "USER");
        when(paymentDAO.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.getPaymentById("missing", currentUser))
                .isInstanceOf(PaymentNotFoundException.class)
                .hasMessageContaining("Payment not found");
    }

    @Test
    void getPaymentById_whenDifferentUser_shouldThrowAccessDenied() {
        CurrentUser currentUser = new CurrentUser(200L, "other", "USER");
        Payment payment = Payment.builder()
                .id("pay-1")
                .orderId(10L)
                .userId(100L)
                .status(PaymentStatus.SUCCESS)
                .build();

        when(paymentDAO.findById("pay-1")).thenReturn(Optional.of(payment));

        assertThatThrownBy(() -> paymentService.getPaymentById("pay-1", currentUser))
                .isInstanceOf(AuthorizationDeniedException.class)
                .hasMessageContaining("Access denied");
    }

    @Test
    void getPayments_whenNonAdmin_shouldFilterByCurrentUserId() {
        CurrentUser currentUser = new CurrentUser(100L, "john", "USER");
        Payment payment = Payment.builder()
                .id("pay-1")
                .orderId(10L)
                .userId(100L)
                .status(PaymentStatus.SUCCESS)
                .build();

        when(paymentDAO.findByCriteria(100L, 10L, PaymentStatus.SUCCESS))
                .thenReturn(List.of(payment));

        List<PaymentResponse> results = paymentService.getPayments(200L, 10L, PaymentStatus.SUCCESS, currentUser);

        assertThat(results).hasSize(1);
        verify(paymentDAO).findByCriteria(100L, 10L, PaymentStatus.SUCCESS);
    }

    @Test
    void getTotalSumForCurrentUser_shouldReturnSum() {
        CurrentUser currentUser = new CurrentUser(100L, "john", "USER");
        LocalDateTime start = LocalDateTime.now().minusDays(7);
        LocalDateTime end = LocalDateTime.now();

        when(paymentDAO.getTotalSumByUserIdAndDateRange(100L, start, end))
                .thenReturn(new BigDecimal("350.00"));

        PaymentSumResponse response = paymentService.getTotalSumForCurrentUser(start, end, currentUser);

        assertThat(response.totalSum()).isEqualTo(new BigDecimal("350.00"));
        assertThat(response.userId()).isEqualTo(100L);
    }

    @Test
    void getTotalSumForAllUsers_whenAdmin_shouldReturnSum() {
        CurrentUser admin = new CurrentUser(999L, "admin", "ADMIN");
        LocalDateTime start = LocalDateTime.now().minusDays(30);
        LocalDateTime end = LocalDateTime.now();

        when(paymentDAO.getTotalSumByDateRange(start, end)).thenReturn(new BigDecimal("15000.00"));

        PaymentSumResponse response = paymentService.getTotalSumForAllUsers(start, end, admin);

        assertThat(response.totalSum()).isEqualTo(new BigDecimal("15000.00"));
        assertThat(response.userId()).isNull();
    }

    @Test
    void getTotalSumForAllUsers_whenNonAdmin_shouldThrowException() {
        CurrentUser user = new CurrentUser(100L, "john", "USER");
        LocalDateTime start = LocalDateTime.now().minusDays(30);
        LocalDateTime end = LocalDateTime.now();

        assertThatThrownBy(() -> paymentService.getTotalSumForAllUsers(start, end, user))
                .isInstanceOf(AuthorizationDeniedException.class);
    }
}
