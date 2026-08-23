package com.beloboki.kafka.producer;

import com.beloboki.kafka.event.PaymentEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentKafkaProducer {

    private final KafkaTemplate<String, PaymentEvent> kafkaTemplate;

    @Value("${kafka.topics.payment-events:payment-events}")
    private String topicName;

    public void sendPaymentEvent(PaymentEvent event) {
        log.info("Sending payment event to Kafka topic {}: {}", topicName, event);
        kafkaTemplate.send(topicName, String.valueOf(event.orderId()), event)
                .whenComplete((result, ex) -> {
                    if (ex == null) {
                        log.info("Payment event sent successfully for orderId: {}", event.orderId());
                    } else {
                        log.error("Failed to send payment event for orderId: {}", event.orderId(), ex);
                    }
                });
    }
}
