package tn.exploretunisia.booking.booking.adapter.out.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.exploretunisia.booking.booking.domain.Booking;
import tn.exploretunisia.booking.booking.domain.BookingStatus;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    Page<Booking> findByCustomerIdOrderByCreatedAtDesc(UUID customerId, Pageable pageable);

    Page<Booking> findByProviderIdOrderByCreatedAtDesc(UUID providerId, Pageable pageable);

    List<Booking> findByScheduleIdOrderByCreatedAtAsc(UUID scheduleId);

    List<Booking> findByScheduleIdAndStatus(UUID scheduleId, BookingStatus status);

    int countByScheduleIdAndStatus(UUID scheduleId, BookingStatus status);

    boolean existsByScheduleIdAndCustomerIdAndStatusIn(UUID scheduleId, UUID customerId, Collection<BookingStatus> statuses);

    int countByCustomerIdAndStatus(UUID customerId, BookingStatus status);

    /**
     * When this person last held places without paying, newest first. Giving up quickly does not count, giving up shortly
     * before the end does.
     */
    @Query(value = """
            SELECT h.changed_at FROM booking b JOIN booking_status_history h ON h.booking_id = b.id
             WHERE b.customer_id = :customer AND b.status IN ('EXPIRED', 'CANCELLED') AND h.from_status = 'PENDING_PAYMENT'
               AND (h.to_status = 'EXPIRED' OR h.to_status = 'CANCELLED' AND h.changed_by = CAST(:customer AS VARCHAR)
                    AND h.changed_at > b.created_at + make_interval(secs => :quick))
               AND h.changed_at > :since
             ORDER BY h.changed_at DESC LIMIT :most""", nativeQuery = true)
    List<Instant> unpaidSince(@Param("customer") UUID customer, @Param("quick") long quickSeconds,
                              @Param("since") Instant since, @Param("most") int most);

    Optional<Booking> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey);

    /**
     * Booking requests of one person wait for each other until the transaction ends, so a repeated
     * request finds the booking of the first one.
     */
    @Query(value = "SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('customer:' || CAST(:customerId AS text), 0))",
            nativeQuery = true)
    int lockCustomer(@Param("customerId") UUID customerId);

    /** Without loading the booking: it is read only once its session is locked. */
    @Query("select b.scheduleId from Booking b where b.id = :id")
    Optional<UUID> findScheduleId(@Param("id") UUID id);

    @Query("select b.customerId from Booking b where b.id = :id")
    Optional<UUID> findCustomerId(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> lock(@Param("id") UUID id);

    @Query("select b.id from Booking b where b.status = :status and b.holdExpiresAt < :now order by b.holdExpiresAt")
    List<UUID> findHoldsBefore(@Param("status") BookingStatus status, @Param("now") Instant now, Limit limit);

    @Query("select b.id from Booking b where b.status = :status and b.sessionEndAt < :before order by b.sessionEndAt")
    List<UUID> findEndedBefore(@Param("status") BookingStatus status, @Param("before") Instant before, Limit limit);
}
