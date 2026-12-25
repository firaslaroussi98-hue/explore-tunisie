package tn.exploretunisia.booking.booking.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.exploretunisia.booking.booking.domain.BookingParticipant;

import java.util.List;
import java.util.UUID;

public interface BookingParticipantRepository extends JpaRepository<BookingParticipant, UUID> {

    List<BookingParticipant> findByBookingId(UUID bookingId);
}
