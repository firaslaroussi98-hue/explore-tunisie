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

    private static final String SUSPENDED = "SUSPENDED";

    private final ActivityCopies copies;
    private final ProcessedEvents processed;
    private final SuspensionListener listener;

    public ActivityDirectory(ActivityCopies copies, ProcessedEvents processed, SuspensionListener listener) {
        this.copies = copies;
        this.processed = processed;
        this.listener = listener;
    }

    @Transactional
    public void activityChanged(UUID eventId, long version, ActivityCopy activity) {
        if (!processed.isNew(eventId)) {
            return;
        }
        String before = copies.statusOf(activity.activityId()).orElse(null);
        // While the provider is suspended nothing changes for the travelers: they were told, and it is still in doubt.
        if (copies.saveUnlessOlder(activity, version) && changesDoubt(before, activity.status(), "PUBLISHED")
                && !SUSPENDED.equals(copies.statusOfProvider(activity.providerId()).orElse(null))) {
            listener.activityChanged(activity.activityId(), activity.providerId(), SUSPENDED.equals(activity.status()));
        }
    }

    @Transactional
    public void providerChanged(UUID eventId, long version, UUID providerId, String status, boolean staysAllowed) {
        if (!processed.isNew(eventId)) {
            return;
        }
        String before = copies.statusOfProvider(providerId).orElse(null);
        if (copies.saveProviderUnlessOlder(providerId, status, staysAllowed, version) && changesDoubt(before, status, "ACTIVE")) {
            listener.providerChanged(providerId, SUSPENDED.equals(status));
        }
    }

    /** An activity that goes from suspended to the archive is not online again. */
    private static boolean changesDoubt(String before, String now, String good) {
        return SUSPENDED.equals(before) ? good.equals(now) : SUSPENDED.equals(now);
    }
}
