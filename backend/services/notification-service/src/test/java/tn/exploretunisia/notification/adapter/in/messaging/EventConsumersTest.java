package tn.exploretunisia.notification.adapter.in.messaging;

import org.junit.jupiter.api.Test;
import tn.exploretunisia.notification.application.EventMessages;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/** What the messages say is tested with the database in NotificationServiceIT. */
class EventConsumersTest {

    private final EventMessages messages = mock(EventMessages.class);
    private final EventReader reader = new EventReader(JsonMapper.builder().build());

    @Test
    void anIncompleteEventFailsSoItReachesTheDeadLetterTopic() {
        assertThatThrownBy(() -> new PaymentEventConsumer(messages, reader).onPaymentChanged(event("{\"amount\":1}")));
        assertThatThrownBy(() -> new BookingEventConsumer(messages, reader).onBookingChanged(event("{\"status\":\"CONFIRMED\"}")));
        assertThatThrownBy(() -> new ProviderEventConsumer(messages, reader).onProviderChanged(event("{}")));
        assertThatThrownBy(() -> new ProviderEventConsumer(messages, reader).onActivityChanged(event("{}")));
        assertThatThrownBy(() -> new ReviewEventConsumer(messages, reader).onReviewChanged(event("{}")));
        assertThatThrownBy(() -> new PaymentEventConsumer(messages, reader).onPaymentChanged("not json"));
        verifyNoInteractions(messages);
    }

    private static String event(String payload) {
        return """
                {"eventId":"00000000-0000-0000-0000-0000000000ff","eventType":"x","schemaVersion":1,"aggregateVersion":1,
                 "occurredAt":"2026-11-07T14:00:00Z","aggregateId":"a","payload":%s}
                """.formatted(payload);
    }
}
