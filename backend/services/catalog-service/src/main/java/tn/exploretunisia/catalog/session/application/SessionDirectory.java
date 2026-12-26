package tn.exploretunisia.catalog.session.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.session.adapter.out.persistence.SessionCopies;
import tn.exploretunisia.commons.event.ProcessedEvents;

import java.time.Instant;
import java.util.UUID;

/** Free places as booking-service last announced them. Only the date filter of the search reads them. */
@Service
public class SessionDirectory {

    private final SessionCopies sessions;
    private final ProcessedEvents processed;

    public SessionDirectory(SessionCopies sessions, ProcessedEvents processed) {
        this.sessions = sessions;
        this.processed = processed;
    }

    @Transactional
    public void availabilityChanged(UUID eventId, UUID sessionId, long version, UUID activityId, Instant startAt,
                                    Instant bookingClosesAt, String status, int remaining, int reserved) {
        if (processed.isNew(eventId)) {
            sessions.saveUnlessOlder(sessionId, version, activityId, startAt, bookingClosesAt, status, remaining, reserved);
        }
    }
}
