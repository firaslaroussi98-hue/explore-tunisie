package tn.exploretunisia.booking.customer.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.booking.booking.adapter.out.persistence.BookingRepository;
import tn.exploretunisia.booking.customer.adapter.out.persistence.CustomerClosures;
import tn.exploretunisia.commons.event.ProcessedEvents;

import java.util.UUID;

/** A traveler closes the account in identity-service, which asks here first and tells us afterwards. */
@Service
public class CustomerClosing {

    private final BookingRepository bookings;
    private final CustomerClosures closures;
    private final ProcessedEvents processed;

    CustomerClosing(BookingRepository bookings, CustomerClosures closures, ProcessedEvents processed) {
        this.bookings = bookings;
        this.closures = closures;
        this.processed = processed;
    }

    @Transactional(readOnly = true)
    public CustomerClosures.Obligations look(UUID customer) {
        return closures.obligations(customer);
    }

    /** A booking request of the same moment waits: either it is counted here, or it is refused. */
    @Transactional
    public CustomerClosures.Obligations stopBooking(UUID customer) {
        bookings.lockCustomer(customer);
        CustomerClosures.Obligations open = closures.obligations(customer);
        if (open.isEmpty()) {
            closures.pause(customer);
        }
        return open;
    }

    @Transactional
    public void closed(UUID eventId, UUID customer, long version) {
        change(eventId, customer, true, version);
    }

    @Transactional
    public void restored(UUID eventId, UUID customer, long version) {
        change(eventId, customer, false, version);
    }

    @Transactional
    public void erased(UUID eventId, UUID customer, long version) {
        if (change(eventId, customer, true, version)) {
            closures.erase(customer);
        }
    }

    private boolean change(UUID eventId, UUID customer, boolean closed, long version) {
        if (!processed.isNew(eventId)) {
            return false;
        }
        bookings.lockCustomer(customer);
        closures.setClosedUnlessOlder(customer, closed, version);
        return true;
    }
}
