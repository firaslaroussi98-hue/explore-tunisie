package tn.exploretunisia.booking.schedule.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;
import tn.exploretunisia.booking.schedule.domain.ScheduleStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ActivityScheduleRepository extends JpaRepository<ActivitySchedule, UUID> {

    /**
     * Atomically reserves {@code count} places. The conditional update is evaluated and
     * applied under a database row lock, so concurrent requests can never oversell even
     * if every application instance performs the check simultaneously.
     *
     * @return 1 when the reservation succeeded, 0 when the schedule is not open or lacks capacity.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ActivitySchedule s
               set s.reserved = s.reserved + :count, s.updatedAt = :now, s.version = s.version + 1
             where s.id = :id
               and s.status = :open
               and s.reserved + :count <= s.capacity
            """)
    int reserveCapacity(@Param("id") UUID id, @Param("count") int count, @Param("open") ScheduleStatus open,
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

    @Query("""
            select s from ActivitySchedule s
             where s.activityId = :activityId
               and s.status = :open
               and s.startAt > :now
             order by s.startAt asc
            """)
    List<ActivitySchedule> findOpenUpcoming(@Param("activityId") UUID activityId,
                                            @Param("open") ScheduleStatus open,
                                            @Param("now") Instant now);
}
