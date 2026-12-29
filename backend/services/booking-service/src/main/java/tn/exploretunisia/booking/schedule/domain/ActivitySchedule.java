package tn.exploretunisia.booking.schedule.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import tn.exploretunisia.booking.activity.domain.ActivityCopy;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * A bookable occurrence of an activity with its own capacity and price.
 *
 * <p>Capacity is not mutated through this entity for reservations: booking-service uses
 * a conditional SQL update (see {@code ActivityScheduleRepository.reserveCapacity}) so
 * the database row lock guarantees two concurrent bookings can never oversell. This
 * entity exposes read access and administrative status changes only.</p>
 */
@Entity
@Table(name = "activity_schedule")
public class ActivitySchedule {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "activity_id", nullable = false, updatable = false)
    private UUID activityId;

    @Column(name = "provider_id", nullable = false, updatable = false)
    private UUID providerId;

    @Column(name = "activity_title", nullable = false)
    private String activityTitle;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Column(name = "booking_closes_at", nullable = false)
    private Instant bookingClosesAt;

    @Column(name = "capacity", nullable = false)
    private int capacity;

    @Column(name = "reserved", nullable = false)
    private int reserved;

    /** Only when it is lower than the price of the activity. */
    @Column(name = "price_amount")
    private Long ownPriceAmount;

    @Column(name = "price_currency", nullable = false, length = 3)
    private String priceCurrency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private ScheduleStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Grows with every change, also with the conditional updates of the repository. */
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected ActivitySchedule() {
        // for JPA
    }

    /** @param ownPrice null when the session costs what its activity costs */
    public static ActivitySchedule open(ActivityCopy activity, Instant startAt, Instant bookingClosesAt, int capacity,
                                        Long ownPrice, Instant now) {
        if (!bookingClosesAt.isAfter(now)) {
            throw ScheduleDomainException.tooSoon();
        }
        if (ownPrice != null && (ownPrice <= 0 || ownPrice > activity.priceAmount())) {
            throw ScheduleDomainException.priceAboveApproved(activity.priceAmount());
        }
        ActivitySchedule schedule = new ActivitySchedule();
        schedule.id = UUID.randomUUID();
        schedule.activityId = activity.activityId();
        schedule.providerId = activity.providerId();
        schedule.activityTitle = activity.title();
        schedule.startAt = startAt;
        schedule.endAt = startAt.plus(activity.durationMinutes(), ChronoUnit.MINUTES);
        schedule.bookingClosesAt = bookingClosesAt;
        schedule.changeCapacity(capacity, activity, now);
        schedule.ownPriceAmount = ownPrice != null && ownPrice == activity.priceAmount() ? null : ownPrice;
        schedule.priceCurrency = activity.priceCurrency();
        schedule.status = ScheduleStatus.OPEN;
        schedule.createdAt = now;
        return schedule;
    }

    /** Staff approved a largest group, often for safety, so a session never has more places. */
    public void changeCapacity(int places, ActivityCopy activity, Instant now) {
        requireUpcoming(now);
        if (places < 1 || places > activity.maxParticipants()) {
            throw ScheduleDomainException.aboveGroupSize(activity.maxParticipants());
        }
        if (places < reserved) {
            throw ScheduleDomainException.belowReserved(reserved);
        }
        this.capacity = places;
        this.updatedAt = now;
    }

    public void close(Instant now) {
        requireUpcoming(now);
        this.status = ScheduleStatus.CLOSED;
        this.updatedAt = now;
    }

    public void reopen(Instant now) {
        requireUpcoming(now);
        this.status = ScheduleStatus.OPEN;
        this.updatedAt = now;
    }

    /** Until its end: the sea can turn bad after the start. */
    public boolean canBeCancelled(Instant now) {
        return status != ScheduleStatus.CANCELLED && endAt.isAfter(now);
    }

    public void cancel(Instant now) {
        if (!canBeCancelled(now)) {
            throw ScheduleDomainException.over();
        }
        this.status = ScheduleStatus.CANCELLED;
        this.updatedAt = now;
    }

    private void requireUpcoming(Instant now) {
        if (status == ScheduleStatus.CANCELLED || !startAt.isAfter(now)) {
            throw ScheduleDomainException.over();
        }
    }

    public boolean acceptsBookings(Instant now) {
        return status == ScheduleStatus.OPEN && bookingClosesAt.isAfter(now);
    }

    public int remainingCapacity() {
        return capacity - reserved;
    }

    public boolean belongsTo(UUID candidateProviderId) {
        return providerId.equals(candidateProviderId);
    }

    public UUID getId() {
        return id;
    }

    public UUID getActivityId() {
        return activityId;
    }

    public UUID getProviderId() {
        return providerId;
    }

    public String getActivityTitle() {
        return activityTitle;
    }

    public Instant getStartAt() {
        return startAt;
    }

    public Duration length() {
        return Duration.between(startAt, endAt);
    }

    public Instant getEndAt() {
        return endAt;
    }

    public Instant getBookingClosesAt() {
        return bookingClosesAt;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getReserved() {
        return reserved;
    }

    public Long getOwnPriceAmount() {
        return ownPriceAmount;
    }

    public String getPriceCurrency() {
        return priceCurrency;
    }

    public ScheduleStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }
}
