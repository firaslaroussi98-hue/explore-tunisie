package tn.exploretunisia.catalog.activity.domain;

import tn.exploretunisia.commons.error.DomainException;

public class ActivityDomainException extends DomainException {

    public ActivityDomainException(String message) {
        super("ACTIVITY_INVALID_STATE", message);
    }

    public static ActivityDomainException illegalTransition(ActivityStatus from, ActivityStatus to) {
        return new ActivityDomainException(
                "Illegal activity transition from %s to %s".formatted(from, to));
    }

    public static ActivityDomainException invalid(String message) {
        return new ActivityDomainException(message);
    }
}
