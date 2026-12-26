package tn.exploretunisia.catalog.activity.domain;

import tn.exploretunisia.commons.error.DomainException;

public class ActivityDomainException extends DomainException {

    public ActivityDomainException(String message) {
        this("ACTIVITY_INVALID_STATE", message);
    }

    public ActivityDomainException(String code, String message) {
        super(code, message);
    }

    public static ActivityDomainException illegalTransition(ActivityStatus from, ActivityStatus to) {
        return new ActivityDomainException(
                "Illegal activity transition from %s to %s".formatted(from, to));
    }

    public static ActivityDomainException invalid(String message) {
        return new ActivityDomainException(message);
    }
}
