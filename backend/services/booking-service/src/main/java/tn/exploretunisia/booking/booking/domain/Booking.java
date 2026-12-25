package tn.exploretunisia.booking.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Booking aggregate.
 *
 * <p>Commercial history is snapshotted at creation time (activity title, unit price and
 * currency) so later catalog edits cannot rewrite the price a customer agreed to.</p>
 */
@Entity
@Table(name = "booking")
public class Booking {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "schedule_id", nullable = false, updatable = false)
    private UUID scheduleId;

    @Column(name = "activity_id", nullable = false, updatable = false)
    private UUID activityId;

    @Column(name = "provider_id", nullable = false, updatable = false)
    private UUID providerId;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Column(name = "activity_title", nullable = false, updatable = false)
    private String activityTitle;

    @Column(name = "unit_price_amount", nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal unitPriceAmount;

    @Column(name = "unit_price_currency", nullable = false, length = 3, updatable = false)
    private String unitPriceCurrency;

    @Column(name = "participants_count", nullable = false, updatable = false)
    private int participantsCount;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "total_currency", nullable = false, length = 3)
    private String totalCurrency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private BookingStatus status;

    @Column(name = "hold_expires_at")
    private Instant holdExpiresAt;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Booking() {
        // for JPA
    }

    public static Booking createHold(UUID customerId, ActivitySchedule schedule, int participantsCount,
                                     Instant now, Instant holdExpiresAt, String idempotencyKey) {
        Objects.requireNonNull(customerId);
        Objects.requireNonNull(schedule);
        if (participantsCount <= 0) {
            throw new BookingDomainException("participantsCount must be positive");
        }
        Booking booking = new Booking();
        booking.id = UUID.randomUUID();
        booking.scheduleId = schedule.getId();
        booking.activityId = schedule.getActivityId();
        booking.providerId = schedule.getProviderId();
        booking.customerId = customerId;
        booking.activityTitle = schedule.getActivityTitle();
        booking.unitPriceAmount = schedule.getPriceAmount();
        booking.unitPriceCurrency = schedule.getPriceCurrency();
        booking.participantsCount = participantsCount;
        booking.totalAmount = schedule.getPriceAmount()
                .multiply(BigDecimal.valueOf(participantsCount))
                .setScale(2, RoundingMode.HALF_UP);
        booking.totalCurrency = schedule.getPriceCurrency();
        booking.status = BookingStatus.PENDING_PAYMENT;
        booking.holdExpiresAt = holdExpiresAt;
        booking.idempotencyKey = idempotencyKey;
        booking.createdAt = now;
        booking.updatedAt = now;
        return booking;
    }

    public void confirm(Instant now) {
        transitionTo(BookingStatus.CONFIRMED, now);
        this.holdExpiresAt = null;
    }

    public void failPayment(Instant now) {
        transitionTo(BookingStatus.PAYMENT_FAILED, now);
        this.holdExpiresAt = null;
    }

    public void expire(Instant now) {
        transitionTo(BookingStatus.EXPIRED, now);
        this.holdExpiresAt = null;
    }

    public void cancel(Instant now) {
        transitionTo(BookingStatus.CANCELLED, now);
        this.holdExpiresAt = null;
    }

    public void complete(Instant now) {
        transitionTo(BookingStatus.COMPLETED, now);
    }

    private void transitionTo(BookingStatus target, Instant now) {
        if (this.status == target) {
            return; // idempotent no-op
        }
        if (!this.status.canTransitionTo(target)) {
            throw BookingDomainException.illegalTransition(this.status, target);
        }
        this.status = target;
        this.updatedAt = now;
    }

    public boolean isOwnedBy(UUID candidateCustomerId) {
        return customerId.equals(candidateCustomerId);
    }

    public boolean belongsToProvider(UUID candidateProviderId) {
        return providerId.equals(candidateProviderId);
    }

    public UUID getId() {
        return id;
    }

    public UUID getScheduleId() {
        return scheduleId;
    }

    public UUID getActivityId() {
        return activityId;
    }

    public UUID getProviderId() {
        return providerId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getActivityTitle() {
        return activityTitle;
    }

    public BigDecimal getUnitPriceAmount() {
        return unitPriceAmount;
    }

    public String getUnitPriceCurrency() {
        return unitPriceCurrency;
    }

    public int getParticipantsCount() {
        return participantsCount;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getTotalCurrency() {
        return totalCurrency;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public Instant getHoldExpiresAt() {
        return holdExpiresAt;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
