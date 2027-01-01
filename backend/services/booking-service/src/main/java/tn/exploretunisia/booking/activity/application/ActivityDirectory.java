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
    private static final String ACTIVE = "ACTIVE";
    private static final String PUBLISHED = "PUBLISHED";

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
        UUID id = activity.activityId();
        // Either its own state or its provider, also when a new version no longer has nights. Who was told hears nothing until no reason is left.
        boolean before = SUSPENDED.equals(copies.statusOf(id).orElse(null)) || copies.isInDoubtForItsProvider(id);
        if (!copies.saveUnlessOlder(activity, version)) {
            return;
        }
        boolean now = SUSPENDED.equals(activity.status()) || copies.isInDoubtForItsProvider(id);
        // An activity that goes from suspended to the archive is not online again.
        if (now && !before || before && !now && PUBLISHED.equals(activity.status())) {
            listener.activityChanged(id, activity.providerId(), now);
        }
    }

    @Transactional
    public void providerChanged(UUID eventId, long version, UUID providerId, String status, boolean staysAllowed) {
        if (!processed.isNew(eventId)) {
            return;
        }
        ActivityCopies.ProviderState before = copies.stateOfProvider(providerId).orElse(new ActivityCopies.ProviderState(null, staysAllowed));
        if (!copies.saveProviderUnlessOlder(providerId, status, staysAllowed, version)) {
            return;
        }
        if (SUSPENDED.equals(before.status()) ? ACTIVE.equals(status) : SUSPENDED.equals(status)) {
            boolean inDoubt = SUSPENDED.equals(status);
            listener.providerChanged(providerId, inDoubt, inDoubt ? before.staysAllowed() : staysAllowed);
        } else if (before.staysAllowed() != staysAllowed && ACTIVE.equals(status)) {
            listener.licenceChanged(providerId, !staysAllowed);
        }
    }
}
