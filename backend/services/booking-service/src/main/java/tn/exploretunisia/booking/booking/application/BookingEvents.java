package tn.exploretunisia.booking.booking.application;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import tn.exploretunisia.booking.booking.domain.Booking;
import tn.exploretunisia.booking.booking.domain.BookingCancellation;
import tn.exploretunisia.booking.booking.domain.CancelledBy;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.web.CorrelationIdFilter;

import java.time.Instant;
import java.util.UUID;

/** All events of a booking, in order, on one topic. Each carries the whole state, without the name or phone. */
@Component
class BookingEvents {

    static final String TOPIC = "booking.booking.v1";
    static final String CREATED = "booking.created.v1";
    static final String CONFIRMED = "booking.confirmed.v1";
    static final String CANCELLED = "booking.cancelled.v1";
    static final String EXPIRED = "booking.expired.v1";
    static final String COMPLETED = "booking.completed.v1";
    static final String NO_SHOW = "booking.no-show.v1";
    /** Its activity or provider was suspended: support decides whether the date takes place. The booking itself did not change. */
    static final String IN_DOUBT = "booking.in-doubt.v1";
    static final String BACK_ON = "booking.back-on.v1";
    /** Money came for a booking that cannot be honoured any more: payment-service gives it back. */
    static final String REFUND_REQUIRED = "booking.refund-required.v1";

    /**
     * @param partnerId    the hotel that sent the traveler; empty when nobody did
     * @param language     of the site when it was booked, for messages to the traveler; empty for old bookings
     * @param refundAmount what a paid booking gives back; empty when it was cancelled before it was paid, and then all that
     *                     still comes goes back
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record State(UUID bookingId, UUID scheduleId, UUID activityId, UUID providerId, UUID customerId, String status,
                 int participantsCount, long totalAmount, String currency, Instant startAt, Instant endAt,
                 String cancellationPolicy, Instant holdExpiresAt, CancelledBy cancelledBy, Long refundAmount,
                 String reason, String activityTitle, String language, UUID partnerId) {
    }

    private final OutboxRecorder outbox;

    BookingEvents(OutboxRecorder outbox) {
        this.outbox = outbox;
    }

    /** @param booking as it was just saved, with its new version */
    void publish(String type, Booking booking, String reason) {
        publish(type, booking, null, null, reason);
    }

    void cancelled(Booking booking, BookingCancellation cancellation) {
        publish(CANCELLED, booking, cancellation.getCancelledBy(), cancellation.getRefundAmount(),
                cancellation.getCancelledBy().announced());
    }

    private void publish(String type, Booking booking, CancelledBy cancelledBy, Long refundAmount, String reason) {
        String id = booking.getId().toString();
        outbox.record(TOPIC, "Booking", id, EventEnvelope.of(type, 1, id, booking.getVersion(),
                MDC.get(CorrelationIdFilter.MDC_KEY),
                new State(booking.getId(), booking.getScheduleId(), booking.getActivityId(), booking.getProviderId(),
                        booking.getCustomerId(), booking.getStatus().name(), booking.getParticipantsCount(),
                        booking.getTotalAmount(), booking.getTotalCurrency(), booking.getSessionStartAt(),
                        booking.getSessionEndAt(), booking.getCancellationPolicy(), booking.getHoldExpiresAt(),
                        cancelledBy, refundAmount, reason, booking.getActivityTitle(), booking.getLanguage(), booking.getPartnerId())));
    }
}
