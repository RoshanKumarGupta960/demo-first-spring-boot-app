package com.example.demo.config;

import com.paypal.http.HttpClient;
import com.paypal.http.Environment;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * PayPalConfig - PayPal API client configuration
 */
@Configuration
@Slf4j
public class PayPalConfig {

    @Data
    @Configuration
    @ConfigurationProperties(prefix = "paypal")
    public static class PayPalProperties {
        private String clientId;
        private String clientSecret;
        private String mode;
        private String returnUrl;
        private String cancelUrl;
    }

    @Bean
    public PayPalProperties paypalProperties() {
        return new PayPalProperties();
    }

    @Bean
    public HttpClient paypalHttpClient(PayPalProperties paypalProperties) {
        log.info("Initializing PayPal HttpClient in {} mode", paypalProperties.getMode());

        Environment environment;
        if ("LIVE".equalsIgnoreCase(paypalProperties.getMode())) {
            log.info("Using PayPal LIVE environment");
            environment = new Environment.Production(
                paypalProperties.getClientId(),
                paypalProperties.getClientSecret()
            );
        } else {
            log.info("Using PayPal SANDBOX environment");
            environment = new Environment.Sandbox(
                paypalProperties.getClientId(),
                paypalProperties.getClientSecret()
            );
        }

        HttpClient client = new HttpClient(environment);
        client.setUserAgent("PaymentService/1.0.0");
        
        log.info("PayPal HttpClient configured successfully");
        return client;
    }
}
