package tn.exploretunisia.booking.booking.domain;

import tn.exploretunisia.commons.error.DomainException;

/** Raised when the atomic capacity reservation fails (no remaining places). */
public class SoldOutException extends DomainException {

    public SoldOutException(java.util.UUID scheduleId) {
        super("SCHEDULE_SOLD_OUT", "No remaining capacity for schedule " + scheduleId);
    }
}
