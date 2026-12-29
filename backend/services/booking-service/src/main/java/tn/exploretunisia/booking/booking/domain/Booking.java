package tn.exploretunisia.booking.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;

import tn.exploretunisia.booking.activity.domain.ActivityCopy;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Booking aggregate.
 *
 * <p>Title, price, currency, cancellation policy and time are copied when it is made, so later
 * edits cannot rewrite what the traveler agreed to.</p>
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

    /** The hotel that sent the traveler, or nobody. It gets a share once the activity took place. */
    @Column(name = "partner_id")
    private UUID partnerId;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Column(name = "activity_title", nullable = false, updatable = false)
    private String activityTitle;

    @Column(name = "unit_price_amount", nullable = false, updatable = false)
    private long unitPriceAmount;

    @Column(name = "unit_price_currency", nullable = false, length = 3, updatable = false)
    private String unitPriceCurrency;

    @Column(name = "participants_count", nullable = false, updatable = false)
    private int participantsCount;

    @Column(name = "total_amount", nullable = false)
    private long totalAmount;

    @Column(name = "total_currency", nullable = false, length = 3)
    private String totalCurrency;

    @Column(name = "cancellation_policy", length = 16, updatable = false)
    private String cancellationPolicy;

    @Column(name = "cancellation_terms", nullable = false, length = 100, updatable = false)
    private String cancellationTerms;

    @Column(name = "session_start_at", nullable = false, updatable = false)
    private Instant sessionStartAt;

    @Column(name = "session_end_at", nullable = false, updatable = false)
    private Instant sessionEndAt;

    /** Empty only for bookings from before these fields. */
    @Column(name = "contact_name", length = 120)
    private String contactName;

    @Column(name = "contact_phone", length = 32)
    private String contactPhone;

    /** Empty when the traveler comes to the meeting point. */
    @Column(name = "pickup_place", length = 120)
    private String pickupPlace;

    @Column(name = "pickup_minutes_before")
    private Integer pickupMinutesBefore;

    @Column(name = "pickup_address", length = 300)
    private String pickupAddress;

    @Column(name = "adults", nullable = false, updatable = false)
    private int adults;

    @Column(name = "children", nullable = false, updatable = false)
    private int children;

    /** Of the site when it was made, for the messages about it. Empty for bookings from before. */
    @Column(name = "language", length = 2, updatable = false)
    private String language;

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

    public static Booking createHold(UUID customerId, ActivitySchedule schedule, ActivityCopy activity, CancellationTerms terms,
                                     Travelers travelers, String language, Instant now, Instant holdExpiresAt,
                                     String idempotencyKey) {
        Booking booking = new Booking();
        booking.id = UUID.randomUUID();
        booking.scheduleId = schedule.getId();
        booking.activityId = schedule.getActivityId();
        booking.providerId = schedule.getProviderId();
        booking.customerId = Objects.requireNonNull(customerId);
        booking.activityTitle = activity.title();
        booking.cancellationPolicy = activity.cancellationPolicy();
        booking.cancellationTerms = terms.toString();
        booking.sessionStartAt = schedule.getStartAt();
        booking.sessionEndAt = schedule.getEndAt();
        booking.unitPriceAmount = activity.priceOf(schedule.getOwnPriceAmount());
        booking.unitPriceCurrency = activity.priceCurrency();
        booking.adults = travelers.adults();
        booking.children = travelers.children();
        booking.participantsCount = travelers.count();
        booking.contactName = travelers.contactName();
        booking.contactPhone = travelers.contactPhone();
        booking.totalAmount = Math.multiplyExact(booking.unitPriceAmount, travelers.count());
        booking.totalCurrency = activity.priceCurrency();
        booking.language = language;
        booking.status = BookingStatus.PENDING_PAYMENT;
        booking.holdExpiresAt = holdExpiresAt;
        booking.idempotencyKey = idempotencyKey;
        booking.createdAt = now;
        booking.updatedAt = now;
        return booking;
    }

    public void broughtBy(UUID partner) {
        partnerId = partner;
    }

    /** @param pickup null when the traveler comes to the meeting point */
    public void fetchAt(Pickup pickup, Instant now) {
        pickupPlace = pickup == null ? null : pickup.place();
        pickupMinutesBefore = pickup == null ? null : pickup.minutesBefore();
        pickupAddress = pickup == null ? null : pickup.address();
        updatedAt = now;
    }

    /** Null when no hotel sent the traveler. Never shown to the traveler or the provider. */
    public UUID getPartnerId() {
        return partnerId;
    }

    public Pickup getPickup() {
        return pickupPlace == null ? null : new Pickup(pickupPlace, pickupMinutesBefore, pickupAddress);
    }

    public void confirm(Instant now) {
        transitionTo(BookingStatus.CONFIRMED, now);
        this.holdExpiresAt = null;
    }

    public void markNoShow(Instant now) {
        transitionTo(BookingStatus.NO_SHOW, now);
    }

    /** Nothing changed, but an event follows: it needs a version of its own. */
    public void touch(Instant now) {
        this.updatedAt = now;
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

    /** What comes back when the traveler cancels at this moment. */
    public long refundAt(Instant now) {
        return getCancellationTerms().refund(totalAmount, sessionStartAt, now);
    }

    /** Until when {@link #refundAt} stays the same; null once nothing comes back. */
    public Instant refundFalls(Instant now) {
        return getCancellationTerms().refundFalls(sessionStartAt, now);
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

    public String getLanguage() {
        return language;
    }

    public String getActivityTitle() {
        return activityTitle;
    }

    public long getUnitPriceAmount() {
        return unitPriceAmount;
    }

    public String getUnitPriceCurrency() {
        return unitPriceCurrency;
    }

    public int getParticipantsCount() {
        return participantsCount;
    }

    public Travelers getTravelers() {
        return new Travelers(contactName, contactPhone, adults, children);
    }

    public String getCancellationPolicy() {
        return cancellationPolicy;
    }

    /** The rule of the day it was booked. */
    public CancellationTerms getCancellationTerms() {
        return CancellationTerms.parse(cancellationTerms);
    }

    public Instant getSessionStartAt() {
        return sessionStartAt;
    }

    public Instant getSessionEndAt() {
        return sessionEndAt;
    }

    public long getVersion() {
        return version;
    }

    public long getTotalAmount() {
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
