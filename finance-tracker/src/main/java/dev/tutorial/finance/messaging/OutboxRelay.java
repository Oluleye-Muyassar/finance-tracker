package dev.tutorial.finance.messaging;

import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private static final Duration PUBLISHED_RETENTION = Duration.ofDays(7);

    private final OutboxEventRepository outbox;
    private final RabbitTemplate rabbit;

    OutboxRelay(OutboxEventRepository outbox, RabbitTemplate rabbit) {
        this.outbox = outbox;
        this.rabbit = rabbit;
    }

    @Scheduled(fixedDelayString = "${app.messaging.outbox-delay:5000}")

    @Transactional
    public void publishBatch() {

        for (var event : outbox.findTop50ByPublishedAtIsNullOrderByOccurredAtAsc()) {
            try {
                event.recordAttempt();

                rabbit.invoke(operations -> {
                    operations.convertAndSend(
                        RabbitMessagingConfig.EXCHANGE,
                        RabbitMessagingConfig.ROUTING_KEY,
                        event.getPayload());

                    operations.waitForConfirmsOrDie(5_000);
                    return null;
                });

                event.markPublished();
            } catch (RuntimeException brokerUnavailable) {

                log.warn("RabbitMQ publish failed; outbox event will be retried: {}",
                    brokerUnavailable.getMessage());
                break;
            }
        }
    }

    @Scheduled(cron = "${app.messaging.purge-cron:0 30 3 * * *}")
    @Transactional
    public void purgePublished() {
        var removed = outbox.deletePublishedBefore(Instant.now().minus(PUBLISHED_RETENTION));
        if (removed > 0) {
            log.info("Purged {} published outbox rows", removed);
        }
    }
}
