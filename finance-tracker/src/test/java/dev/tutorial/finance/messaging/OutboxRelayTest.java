package dev.tutorial.finance.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

@ExtendWith(MockitoExtension.class)
class OutboxRelayTest {
    @Mock OutboxEventRepository outbox;
    @Mock RabbitTemplate rabbit;
    @InjectMocks OutboxRelay relay;

    private static OutboxEvent pending() {
        return new OutboxEvent(UUID.randomUUID(), UUID.randomUUID(), "TransactionCreated", "{}", Instant.now());
    }

    @Test void confirmedEventsAreMarkedPublished() {
        var first = pending();
        var second = pending();
        when(outbox.findTop50ByPublishedAtIsNullOrderByOccurredAtAsc()).thenReturn(List.of(first, second));
        when(rabbit.invoke(any())).thenReturn(null);

        relay.publishBatch();

        assertThat(first.getPublishedAt()).isNotNull();
        assertThat(second.getPublishedAt()).isNotNull();
        assertThat(first.getAttempts()).isEqualTo(1);
        verify(rabbit, times(2)).invoke(any());
    }

    @Test void brokerFailureLeavesEventPendingAndStopsTheBatch() {
        var first = pending();
        var second = pending();
        when(outbox.findTop50ByPublishedAtIsNullOrderByOccurredAtAsc()).thenReturn(List.of(first, second));
        when(rabbit.invoke(any())).thenThrow(new AmqpException("broker down"));

        relay.publishBatch();

        assertThat(first.getPublishedAt()).isNull();
        assertThat(first.getAttempts()).isEqualTo(1);
        assertThat(second.getAttempts()).isZero();
        verify(rabbit, times(1)).invoke(any());
    }

    @Test void nothingPendingMeansNoBrokerCall() {
        when(outbox.findTop50ByPublishedAtIsNullOrderByOccurredAtAsc()).thenReturn(List.of());

        relay.publishBatch();

        verifyNoInteractions(rabbit);
    }
}
