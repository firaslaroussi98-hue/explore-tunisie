package tn.exploretunisia.booking.integration.catalog;

import tn.exploretunisia.commons.error.DomainException;

import java.util.UUID;

public class ActivityNotAvailableException extends DomainException {

    public ActivityNotAvailableException(UUID activityId) {
        super("ACTIVITY_NOT_AVAILABLE", "Activity is not published or does not exist: " + activityId);
    }
}
