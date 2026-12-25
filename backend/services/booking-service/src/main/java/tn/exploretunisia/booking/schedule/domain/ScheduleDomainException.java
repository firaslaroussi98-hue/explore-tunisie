package tn.exploretunisia.booking.schedule.domain;

import tn.exploretunisia.commons.error.DomainException;

public class ScheduleDomainException extends DomainException {

    public ScheduleDomainException(String message) {
        super("SCHEDULE_INVALID", message);
    }
}
