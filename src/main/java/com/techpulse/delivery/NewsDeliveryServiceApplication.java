package com.techpulse.delivery;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

@SpringBootApplication
public class NewsDeliveryServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(NewsDeliveryServiceApplication.class, args);
    }

    @Bean
    public RestTemplate restTemplate(
            @Value("${ingestion.service.timeout-ms:10000}") int timeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Math.min(timeoutMs, 5000));
        factory.setReadTimeout(timeoutMs);
        return new RestTemplate(factory);
    }
}
