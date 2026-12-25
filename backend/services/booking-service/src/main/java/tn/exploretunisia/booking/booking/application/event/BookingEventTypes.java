package tn.exploretunisia.booking.booking.application.event;

/** Event type names also serve as Kafka topic names for booking-owned events. */
public final class BookingEventTypes {

    public static final String BOOKING_CREATED = "booking.created.v1";
    public static final String BOOKING_CONFIRMED = "booking.confirmed.v1";
    public static final String BOOKING_CANCELLED = "booking.cancelled.v1";
    public static final String BOOKING_EXPIRED = "booking.expired.v1";
    public static final String BOOKING_COMPLETED = "booking.completed.v1";
    public static final String BOOKING_PAYMENT_FAILED = "booking.payment-failed.v1";
    /**
     * A verified payment arrived after the booking could no longer be confirmed (expired,
     * cancelled or failed). payment-service must refund the captured amount.
     */
    public static final String BOOKING_REFUND_REQUIRED = "booking.refund-required.v1";

    private BookingEventTypes() {
    }
}
