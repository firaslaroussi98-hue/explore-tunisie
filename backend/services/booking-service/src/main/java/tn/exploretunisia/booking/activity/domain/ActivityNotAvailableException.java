package tn.exploretunisia.booking.activity.domain;

import tn.exploretunisia.commons.error.DomainException;

import java.util.UUID;

public class ActivityNotAvailableException extends DomainException {

    public ActivityNotAvailableException(UUID activityId) {
        super("ACTIVITY_NOT_AVAILABLE", "This activity cannot be booked now: " + activityId);
    }
}
