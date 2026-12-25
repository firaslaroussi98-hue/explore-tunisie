package tn.exploretunisia.payment.payment.application.port.out;

import tn.exploretunisia.commons.event.EventEnvelope;

/**
 * Outbound port for reliable domain-event publication. The transactional-outbox adapter is
 * the production implementation; tests can provide a recording double.
 */
public interface DomainEventPublisher {

    void publish(String aggregateType, String aggregateId, EventEnvelope<?> envelope);
}
