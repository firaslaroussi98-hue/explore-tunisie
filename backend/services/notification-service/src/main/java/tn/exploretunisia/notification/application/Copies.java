package tn.exploretunisia.notification.application;

import tn.exploretunisia.notification.domain.BookingCopy;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** What the events of other services said last. */
public interface Copies {

    /**
     * @param remindAt when the reminder is due, or empty for none
     * @return false when a newer version is already here
     */
    boolean save(BookingCopy booking, Instant remindAt);

    Optional<BookingCopy> booking(UUID bookingId);

    /** Locks the bookings whose reminder is due; it is then no longer due. */
    List<BookingCopy> takeDueReminders(Instant now, int most);

    /** @return false when a newer version is already here */
    boolean saveProvider(UUID providerId, long version, UUID userId);

    /** The account of the person behind a provider. */
    Optional<UUID> userOf(UUID providerId);

    /** @return false when a newer version is already here */
    boolean saveAccount(UUID userId, boolean closed, long version);

    boolean isClosed(UUID userId);

    int deleteBookingsBefore(Instant start);
}
