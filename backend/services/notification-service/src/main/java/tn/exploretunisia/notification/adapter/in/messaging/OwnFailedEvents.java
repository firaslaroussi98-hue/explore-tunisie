package tn.exploretunisia.notification.adapter.in.messaging;

import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.kafka.FailedEventAlert;
import tn.exploretunisia.notification.application.StaffAlerts;
import tn.exploretunisia.notification.domain.StaffProblem;

import java.util.UUID;

/** This service tells the team, so it needs no event for its own failures. */
@Component
class OwnFailedEvents implements FailedEventAlert {

    private final StaffAlerts alerts;

    OwnFailedEvents(StaffAlerts alerts) {
        this.alerts = alerts;
    }

    @Override
    public void givenUp(UUID failedEvent, String topic) {
        alerts.report(StaffProblem.EVENT_GIVEN_UP);
    }
}
