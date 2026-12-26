package tn.exploretunisia.commons.kafka;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.ListenerExecutionFailedException;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.transaction.CannotCreateTransactionException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.when;

/** A broken event must not block the others; an unavailable database must not lose one. */
class KafkaErrorHandlingTest {

    private final KafkaTemplate<?, ?> kafka = mock();
    private final MessageListenerContainer container = mock();
    private final DefaultErrorHandler handler =
            new KafkaErrorHandlingAutoConfiguration().kafkaErrorHandler(kafka);

    @Test
    void aBrokenEventIsGivenUpAfterAFewAttempts() {
        failFiveTimes(new IllegalArgumentException("incomplete"));
        assertThat(sentToTheDeadLetterTopic()).isPositive();
    }

    @Test
    void anEventWaitsAsLongAsTheDatabaseIsUnavailable() {
        failFiveTimes(new CannotCreateTransactionException("down"));
        failFiveTimes(new IllegalStateException(new DataAccessResourceFailureException("down")));
        assertThat(sentToTheDeadLetterTopic()).isZero();
    }

    private long sentToTheDeadLetterTopic() {
        return mockingDetails(kafka).getInvocations().stream()
                .filter(call -> call.getMethod().getName().equals("send")).count();
    }

    private void failFiveTimes(Exception cause) {
        when(container.isRunning()).thenReturn(true);
        var event = new ConsumerRecord<Object, Object>("topic", 0, 7, "key", "value");
        Consumer<?, ?> consumer = mock();
        for (int attempt = 0; attempt < 5; attempt++) {
            try {
                handler.handleRemaining(new ListenerExecutionFailedException("failed", cause),
                        List.of(event), consumer, container);
            } catch (RuntimeException retry) {
                // The container reads the event again.
            }
        }
    }
}
