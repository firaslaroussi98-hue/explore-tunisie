package tn.exploretunisia.booking.provider.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.booking.provider.adapter.out.persistence.ProviderPauses;

import java.util.UUID;

/** A provider closes the account in identity-service, which asks here first and tells us afterwards. */
@Service
public class ProviderClosing {

    private final ProviderPauses pauses;

    ProviderClosing(ProviderPauses pauses) {
        this.pauses = pauses;
    }

    @Transactional(readOnly = true)
    public int openBookings(UUID provider) {
        return pauses.openBookings(provider);
    }

    /** A booking request of the same moment waits: either it is counted here, or it is refused. */
    @Transactional
    public int stopSelling(UUID provider) {
        pauses.hold(provider);
        int open = pauses.openBookings(provider);
        if (open == 0) {
            pauses.pause(provider);
        }
        return open;
    }
}
