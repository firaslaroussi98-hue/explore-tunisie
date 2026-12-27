package tn.exploretunisia.notification.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.work.WaitingWork;
import tn.exploretunisia.notification.application.WaitingWorkBook;
import tn.exploretunisia.notification.domain.StaffWork;

/** Every morning each service counts the work that waits for the team. A repeated event only says the same again. */
@Component
class WaitingWorkConsumer {

    private final WaitingWorkBook book;
    private final EventReader events;

    WaitingWorkConsumer(WaitingWorkBook book, EventReader events) {
        this.book = book;
        this.events = events;
    }

    @KafkaListener(topics = WaitingWork.TOPIC)
    void onCounted(String message) {
        EventEnvelope<WaitingWork.Counted> event = events.read(message, WaitingWork.Counted.class);
        WaitingWork.Counted work = event.payload();
        if (work.service() == null || work.work() == null || work.count() < 0) {
            throw new IllegalArgumentException("Incomplete event " + event.eventId());
        }
        book.save(work.service(), StaffWork.of(work.work()), work.count(), event.occurredAt());
    }
}
