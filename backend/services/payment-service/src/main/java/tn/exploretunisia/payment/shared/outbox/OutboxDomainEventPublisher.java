package tn.exploretunisia.payment.shared.outbox;

import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.payment.payment.application.port.out.DomainEventPublisher;

@Component
public class OutboxDomainEventPublisher implements DomainEventPublisher {

    private final OutboxRecorder outbox;

    public OutboxDomainEventPublisher(OutboxRecorder outbox) {
        this.outbox = outbox;
    }

    @Override
    public void publish(String aggregateType, String aggregateId, EventEnvelope<?> envelope) {
        outbox.record(aggregateType, aggregateId, envelope);
    }
}
