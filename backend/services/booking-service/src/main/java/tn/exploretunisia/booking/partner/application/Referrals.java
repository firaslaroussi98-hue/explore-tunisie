package tn.exploretunisia.booking.partner.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.booking.partner.adapter.out.persistence.PartnerCopies;
import tn.exploretunisia.commons.event.ProcessedEvents;

import java.util.Optional;
import java.util.UUID;

/** Which hotel brought a booking, and what is still open for a hotel that closes its account. */
@Service
public class Referrals {

    /** @param earned bookings that took place: payment-service must know as many before the account is really at zero */
    public record Brought(int open, int earned) {
    }

    private final PartnerCopies partners;
    private final ProcessedEvents processed;
    private final boolean enabled;

    public Referrals(PartnerCopies partners, ProcessedEvents processed, @Value("${etx.partners.enabled}") boolean enabled) {
        this.partners = partners;
        this.processed = processed;
        this.enabled = enabled;
    }

    /**
     * Empty for a code that does not work (any more) and for the hotel's own booking. That never stops the traveler: the price
     * is the same, and nobody is told, because the code came from a link and not from them.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<UUID> find(String code, UUID customer) {
        if (!enabled || code == null) {
            return Optional.empty();
        }
        return partners.withCode(code).filter(partner -> {
            partners.share(partner);
            return partners.mayEarn(partner, customer);
        });
    }

    /** Before the session is locked, like for a new booking: the closing of the account must wait or be seen. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void shareOf(UUID booking) {
        partners.ofBooking(booking).ifPresent(partners::share);
    }

    /** After {@link #shareOf}. For a booking that had expired and comes back: it counts like a new one. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean stillEarns(UUID partner, UUID customer) {
        return enabled && partners.mayEarn(partner, customer);
    }

    @Transactional
    public void partnerChanged(UUID eventId, long version, UUID partner, UUID user, String code, String status) {
        if (processed.isNew(eventId)) {
            partners.saveUnlessOlder(partner, user, code, status, version);
        }
    }

    @Transactional(readOnly = true)
    public Brought look(UUID partner) {
        return new Brought(partners.openBookings(partner), partners.earnedBookings(partner));
    }

    /** A booking of the same moment waits: either it is counted here, or it counts for nobody. */
    @Transactional
    public Brought stop(UUID partner) {
        partners.hold(partner);
        Brought brought = look(partner);
        if (brought.open() == 0) {
            partners.pause(partner);
        }
        return brought;
    }
}
