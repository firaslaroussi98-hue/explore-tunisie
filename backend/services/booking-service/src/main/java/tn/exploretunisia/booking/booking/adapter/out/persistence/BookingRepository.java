package tn.exploretunisia.booking.booking.adapter.out.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.exploretunisia.booking.booking.domain.Booking;
import tn.exploretunisia.booking.booking.domain.BookingStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    Page<Booking> findByCustomerIdOrderByCreatedAtDesc(UUID customerId, Pageable pageable);

    Page<Booking> findByProviderIdOrderByCreatedAtDesc(UUID providerId, Pageable pageable);

    Optional<Booking> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey);

    List<Booking> findTop100ByStatusAndHoldExpiresAtBeforeOrderByHoldExpiresAtAsc(BookingStatus status,
                                                                                 Instant now);
}
