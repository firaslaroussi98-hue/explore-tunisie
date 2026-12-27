package tn.exploretunisia.commons.kafka;

import java.util.UUID;

/** Tells the team that a message between services was given up. Called in the transaction that stores it. */
@FunctionalInterface
public interface FailedEventAlert {

    String TOPIC = "operations.failure.v1";
    String EVENT_GIVEN_UP = "event.given-up.v1";

    /** @param topic where the event came from; never its content */
    record Payload(String service, String topic) {
    }

    void givenUp(UUID failedEvent, String topic);
}
