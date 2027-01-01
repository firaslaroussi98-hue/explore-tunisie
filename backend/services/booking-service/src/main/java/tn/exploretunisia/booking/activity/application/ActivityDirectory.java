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
        // While the provider is suspended or lacks the licence nothing changes for the travelers: they were told, and it is still in doubt.
        if (copies.saveUnlessOlder(activity, version) && changesDoubt(before, activity.status(), "PUBLISHED")
                && !copies.isInDoubtForItsProvider(activity.activityId())) {
            listener.activityChanged(activity.activityId(), activity.providerId(), SUSPENDED.equals(activity.status()));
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
        if (changesDoubt(before.status(), status, ACTIVE)) {
            boolean inDoubt = SUSPENDED.equals(status);
            listener.providerChanged(providerId, inDoubt, inDoubt ? before.staysAllowed() : staysAllowed);
        } else if (before.staysAllowed() != staysAllowed && ACTIVE.equals(status)) {
            listener.licenceChanged(providerId, !staysAllowed);
        }
    }

    /** An activity that goes from suspended to the archive is not online again. */
    private static boolean changesDoubt(String before, String now, String good) {
        return SUSPENDED.equals(before) ? good.equals(now) : SUSPENDED.equals(now);
    }
}
