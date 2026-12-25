package tn.exploretunisia.booking.booking.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.exploretunisia.booking.booking.domain.BookingCancellation;

import java.util.Optional;
import java.util.UUID;

public interface BookingCancellationRepository extends JpaRepository<BookingCancellation, UUID> {

    Optional<BookingCancellation> findByBookingId(UUID bookingId);
}
