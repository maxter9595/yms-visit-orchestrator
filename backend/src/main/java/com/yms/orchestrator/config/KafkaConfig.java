package com.yms.orchestrator.config;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

/**
 * Kafka error handling: retries with exponential backoff (1s, 2s, 4s, 8s, 16s,
 * 32s, capped at 60s of elapsed time), then publishes to a per-topic DLQ
 * ({@code <topic>.DLT}). Malformed messages are not retried.
 */
@Configuration
public class KafkaConfig {

    @Value("${yms.kafka.retry.initial-interval-ms:1000}")
    private long initialIntervalMs;

    @Value("${yms.kafka.retry.multiplier:2.0}")
    private double multiplier;

    @Value("${yms.kafka.retry.max-interval-ms:32000}")
    private long maxIntervalMs;

    @Value("${yms.kafka.retry.max-elapsed-ms:60000}")
    private long maxElapsedMs;

    @Bean
    public CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (ConsumerRecord<?, ?> record, Exception ex) ->
                        new TopicPartition(record.topic() + ".DLT", record.partition()));

        ExponentialBackOff backOff = new ExponentialBackOff(initialIntervalMs, multiplier);
        backOff.setMaxInterval(maxIntervalMs);
        backOff.setMaxElapsedTime(maxElapsedMs);

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        // Malformed / unknown payloads are permanently bad -> straight to DLQ.
        handler.addNotRetryableExceptions(IllegalArgumentException.class);
        return handler;
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> kafkaListenerContainerFactory(
            ConsumerFactory<String, String> consumerFactory,
            CommonErrorHandler kafkaErrorHandler) {
        ConcurrentKafkaListenerContainerFactory<String, String> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);
        factory.setCommonErrorHandler(kafkaErrorHandler);
        // A custom factory bypasses Boot's configurer, so apply ack-mode explicitly.
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        return factory;
    }
}
