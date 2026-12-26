package tn.exploretunisia.booking.schedule.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.Objects;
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

    @Column(name = "capacity", nullable = false)
    private int capacity;

    @Column(name = "reserved", nullable = false)
    private int reserved;

    @Column(name = "price_amount", nullable = false)
    private long priceAmount;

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

    public static ActivitySchedule open(UUID activityId, UUID providerId, String activityTitle,
                                        Instant startAt, Instant endAt, int capacity,
                                        long priceAmount, String priceCurrency, Instant now) {
        Objects.requireNonNull(activityId);
        Objects.requireNonNull(providerId);
        Objects.requireNonNull(activityTitle);
        Objects.requireNonNull(startAt);
        Objects.requireNonNull(endAt);
        if (!endAt.isAfter(startAt)) {
            throw new ScheduleDomainException("endAt must be after startAt");
        }
        if (capacity <= 0) {
            throw new ScheduleDomainException("capacity must be positive");
        }
        if (priceAmount <= 0) {
            throw new ScheduleDomainException("price must be greater than zero");
        }
        if (priceCurrency == null || !priceCurrency.matches("[A-Z]{3}")) {
            throw new ScheduleDomainException("currency must be a 3-letter ISO code");
        }
        ActivitySchedule schedule = new ActivitySchedule();
        schedule.id = UUID.randomUUID();
        schedule.activityId = activityId;
        schedule.providerId = providerId;
        schedule.activityTitle = activityTitle;
        schedule.startAt = startAt;
        schedule.endAt = endAt;
        schedule.capacity = capacity;
        schedule.reserved = 0;
        schedule.priceAmount = priceAmount;
        schedule.priceCurrency = priceCurrency;
        schedule.status = ScheduleStatus.OPEN;
        schedule.createdAt = now;
        schedule.updatedAt = now;
        return schedule;
    }

    public void close(Instant now) {
        this.status = ScheduleStatus.CLOSED;
        this.updatedAt = now;
    }

    public void cancel(Instant now) {
        this.status = ScheduleStatus.CANCELLED;
        this.updatedAt = now;
    }

    public int remainingCapacity() {
        return capacity - reserved;
    }

    public boolean isOpen() {
        return status == ScheduleStatus.OPEN;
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

    public Instant getEndAt() {
        return endAt;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getReserved() {
        return reserved;
    }

    public long getPriceAmount() {
        return priceAmount;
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
