package tn.exploretunisia.booking.activity.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.booking.activity.adapter.out.persistence.ActivityCopies;
import tn.exploretunisia.booking.activity.domain.ActivityCopy;
import tn.exploretunisia.commons.event.ProcessedEvents;

import java.util.UUID;

/** Keeps the copies of activities and providers up to date. */
@Service
public class ActivityDirectory {

    private final ActivityCopies copies;
    private final ProcessedEvents processed;

    public ActivityDirectory(ActivityCopies copies, ProcessedEvents processed) {
        this.copies = copies;
        this.processed = processed;
    }

    @Transactional
    public void activityChanged(UUID eventId, long version, ActivityCopy activity) {
        if (processed.isNew(eventId)) {
            copies.saveUnlessOlder(activity, version);
        }
    }

    @Transactional
    public void providerChanged(UUID eventId, long version, UUID providerId, String status) {
        if (processed.isNew(eventId)) {
            copies.saveProviderUnlessOlder(providerId, status, version);
        }
    }
}
