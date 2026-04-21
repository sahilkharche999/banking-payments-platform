package com.payments.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    public static final String TOPIC_DEBIT_SOURCE       = "transfer.debit-source";
    public static final String TOPIC_CREDIT_DESTINATION = "transfer.credit-destination";
    public static final String TOPIC_NOTIFY_WEBHOOK     = "transfer.notify-webhook";
    public static final String TOPIC_DEBIT_REVERSED     = "transfer.debit-reversed";

    @Bean
    public NewTopic debitSourceTopic() {
        return TopicBuilder.name(TOPIC_DEBIT_SOURCE).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic creditDestinationTopic() {
        return TopicBuilder.name(TOPIC_CREDIT_DESTINATION).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic notifyWebhookTopic() {
        return TopicBuilder.name(TOPIC_NOTIFY_WEBHOOK).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic debitReversedTopic() {
        return TopicBuilder.name(TOPIC_DEBIT_REVERSED).partitions(3).replicas(1).build();
    }
}
