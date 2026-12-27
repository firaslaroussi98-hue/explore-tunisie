package tn.exploretunisia.booking.provider.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.booking.provider.adapter.out.persistence.ProviderPauses;

import java.util.UUID;

/** A provider closes the account in identity-service, which asks here first and tells us afterwards. */
@Service
public class ProviderClosing {

    /** @param earned bookings that brought money: payment-service must know as many before the account is really at zero */
    public record Sales(int open, int earned) {
    }

    private final ProviderPauses pauses;

    ProviderClosing(ProviderPauses pauses) {
        this.pauses = pauses;
    }

    @Transactional(readOnly = true)
    public Sales look(UUID provider) {
        return new Sales(pauses.openBookings(provider), pauses.earnedBookings(provider));
    }

    /** A booking request of the same moment waits: either it is counted here, or it is refused. */
    @Transactional
    public Sales stopSelling(UUID provider) {
        pauses.hold(provider);
        Sales sales = look(provider);
        if (sales.open() == 0) {
            pauses.pause(provider);
        }
        return sales;
    }
}
