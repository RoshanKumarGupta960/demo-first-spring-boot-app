package com.example.demo.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.TopicBuilder;

/**
 * KafkaConfig - Kafka configuration
 */
@Configuration
@EnableKafka
@Slf4j
public class KafkaConfig {

    public static final String PAYMENT_EVENTS_TOPIC = "payment-events";
    public static final int PARTITIONS = 3;
    public static final int REPLICAS = 1;

    @Bean
    public NewTopic paymentEventsTopic() {
        log.info("Creating Kafka topic: {}", PAYMENT_EVENTS_TOPIC);
        return TopicBuilder.name(PAYMENT_EVENTS_TOPIC)
            .partitions(PARTITIONS)
            .replicas(REPLICAS)
            .config("retention.ms", String.valueOf(7 * 24 * 60 * 60 * 1000)) // 7 days
            .config("cleanup.policy", "delete")
            .config("compression.type", "snappy")
            .build();
    }
}
