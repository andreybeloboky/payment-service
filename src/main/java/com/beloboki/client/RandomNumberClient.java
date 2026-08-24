package com.beloboki.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import static java.util.concurrent.ThreadLocalRandom.current;

@Component
@Slf4j
public class RandomNumberClient {

    private final WebClient webClient;
    private final String randomApiUrl;

    public RandomNumberClient(
            WebClient.Builder webClientBuilder,
            @Value("${external.random-api.url:https://www.randomnumberapi.com/api/v1.0/random?min=1&max=100&count=1}")
            String randomApiUrl) {
        this.webClient = webClientBuilder.build();
        this.randomApiUrl = randomApiUrl;
    }

    public int fetchRandomNumber() {
        try {
            String response =
                    webClient
                            .get()
                            .uri(randomApiUrl)
                            .retrieve()
                            .bodyToMono(String.class)
                            .block();

            if (response != null && !response.isBlank()) {
                String cleaned = response.replaceAll("[\\[\\]\\s\"]", "");
                if (!cleaned.isEmpty()) {
                    String firstNumber = cleaned.split(",")[0];
                    return Integer.parseInt(firstNumber);
                }
            }
        } catch (Exception e) {
            log.warn(
                    "External random API call failed: {}, falling back to local random generator",
                    e.getMessage());
        }
        return current().nextInt(1, 101);
    }
}
