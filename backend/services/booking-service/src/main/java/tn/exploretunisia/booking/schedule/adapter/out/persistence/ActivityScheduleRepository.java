package tn.exploretunisia.booking.schedule.adapter.out.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;
import tn.exploretunisia.booking.schedule.domain.ScheduleStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ActivityScheduleRepository extends JpaRepository<ActivitySchedule, UUID> {

    /**
     * Atomically reserves {@code count} places. The conditional update is evaluated and
     * applied under a database row lock, so concurrent requests can never oversell even
     * if every application instance performs the check simultaneously.
     *
     * @param largestGroup what staff approved last; it may be less than the session was opened with
     * @return 1 when the reservation succeeded, 0 when the session takes no bookings or lacks capacity.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ActivitySchedule s
               set s.reserved = s.reserved + :count, s.updatedAt = :now, s.version = s.version + 1
             where s.id = :id
               and s.status = tn.exploretunisia.booking.schedule.domain.ScheduleStatus.OPEN
               and s.bookingClosesAt > :now
               and s.reserved + :count <= s.capacity
               and s.reserved + :count <= :largestGroup
            """)
    int reserveCapacity(@Param("id") UUID id, @Param("count") int count, @Param("largestGroup") int largestGroup,
                        @Param("now") Instant now);

    /** Atomically releases places. Never drops below zero. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ActivitySchedule s
               set s.reserved = s.reserved - :count, s.updatedAt = :now, s.version = s.version + 1
             where s.id = :id
               and s.reserved >= :count
            """)
    int releaseCapacity(@Param("id") UUID id, @Param("count") int count, @Param("now") Instant now);

    /** Everything that changes a booking locks its session first and the booking second, so nobody waits in a circle. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ActivitySchedule s where s.id = :id")
    Optional<ActivitySchedule> lock(@Param("id") UUID id);

    /** Two requests to create sessions of one activity wait for each other until the transaction ends. */
    @Query(value = "SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('sessions:' || CAST(:activityId AS text), 0))",
            nativeQuery = true)
    int lockActivity(@Param("activityId") UUID activityId);

    boolean existsByActivityIdAndStartAtAndStatusNot(UUID activityId, Instant startAt, ScheduleStatus status);

    /** At most 200; the next ones follow when asked from the last day. */
    @Query("""
            select s from ActivitySchedule s
             where s.activityId = :activityId
               and s.status = tn.exploretunisia.booking.schedule.domain.ScheduleStatus.OPEN
               and s.bookingClosesAt > :now and s.startAt >= :from
             order by s.startAt asc
             limit 200
            """)
    List<ActivitySchedule> findBookable(@Param("activityId") UUID activityId, @Param("from") Instant from,
                                        @Param("now") Instant now);

    @Query("""
            select s from ActivitySchedule s
             where s.providerId = :providerId and s.endAt > :now
               and s.status <> tn.exploretunisia.booking.schedule.domain.ScheduleStatus.CANCELLED
             order by s.startAt asc, s.id asc
            """)
    List<ActivitySchedule> findNext(@Param("providerId") UUID providerId, @Param("now") Instant now, Limit limit);

    @Query("""
            select s from ActivitySchedule s
             where s.providerId = :providerId and s.startAt >= :from and s.startAt < :until
             order by s.startAt asc, s.id asc
            """)
    List<ActivitySchedule> findForProvider(@Param("providerId") UUID providerId, @Param("from") Instant from,
                                           @Param("until") Instant until);
}
