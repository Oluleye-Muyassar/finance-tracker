package dev.tutorial.finance.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(
    name = "app.messaging.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class RabbitMessagingConfig {
    public static final String EXCHANGE = "finance.events";
    public static final String TRANSACTION_QUEUE = "finance.transaction-created.audit";
    public static final String ROUTING_KEY = "transaction.created";
    public static final String DEAD_LETTER_EXCHANGE = "finance.events.dlx";
    public static final String DEAD_LETTER_QUEUE = "finance.transaction-created.audit.dlq";

    @Bean
    DirectExchange financeExchange() {

        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean
    DirectExchange deadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    Queue transactionQueue() {

        return QueueBuilder.durable(TRANSACTION_QUEUE)
            .deadLetterExchange(DEAD_LETTER_EXCHANGE)
            .deadLetterRoutingKey(ROUTING_KEY)
            .build();
    }

    @Bean
    Queue transactionDeadLetterQueue() {

        return QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    Binding transactionBinding(Queue transactionQueue, DirectExchange financeExchange) {

        return BindingBuilder.bind(transactionQueue).to(financeExchange).with(ROUTING_KEY);
    }

    @Bean
    Binding deadLetterBinding(Queue transactionDeadLetterQueue, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(transactionDeadLetterQueue).to(deadLetterExchange).with(ROUTING_KEY);
    }
}
