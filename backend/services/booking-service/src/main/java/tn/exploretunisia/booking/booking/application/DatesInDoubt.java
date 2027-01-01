package tn.exploretunisia.booking.booking.application;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.booking.activity.adapter.out.persistence.ActivityCopies;
import tn.exploretunisia.booking.activity.application.SuspensionListener;
import tn.exploretunisia.booking.booking.adapter.out.persistence.BookingRepository;
import tn.exploretunisia.booking.booking.domain.Booking;
import tn.exploretunisia.booking.provider.adapter.out.persistence.ProviderPauses;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Who paid for a date hears at once that it may not take place (ADR-0028). The bookings stay as they are until support
 * decides, so nothing here locks or changes them.
 */
@Component
class DatesInDoubt implements SuspensionListener {

    private static final String SUSPENDED = "SUSPENDED";

    private final BookingRepository bookings;
    private final ActivityCopies activities;
    private final BookingEvents events;
    private final ProviderPauses providers;
    private final Clock clock;

    DatesInDoubt(BookingRepository bookings, ActivityCopies activities, BookingEvents events, ProviderPauses providers, Clock clock) {
        this.bookings = bookings;
        this.activities = activities;
        this.events = events;
        this.providers = providers;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void activityChanged(UUID activity, UUID provider, boolean inDoubt) {
        providers.hold(provider); // a payment of the same moment is counted here, or sees the suspension itself
        tell(bookings.findPaidAhead(activity, Instant.now(clock)), inDoubt);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void providerChanged(UUID provider, boolean inDoubt, boolean withNights) {
        providers.hold(provider);
        tell(bookings.findPaidAheadOfProvider(provider, true, withNights), inDoubt);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void licenceChanged(UUID provider, boolean inDoubt) {
        providers.hold(provider);
        tell(bookings.findPaidAheadOfProvider(provider, false, true), inDoubt);
    }

    /** For a payment that arrives after the suspension, or after the loss of the licence. */
    void confirmed(Booking booking) {
        if (SUSPENDED.equals(activities.statusOf(booking.getActivityId()).orElse(null))
                || activities.isInDoubtForItsProvider(booking.getActivityId())) {
            tell(List.of(booking), true);
        }
    }

    private void tell(List<Booking> paid, boolean inDoubt) {
        paid.forEach(booking -> events.publish(inDoubt ? BookingEvents.IN_DOUBT : BookingEvents.BACK_ON, booking, null));
    }
}
