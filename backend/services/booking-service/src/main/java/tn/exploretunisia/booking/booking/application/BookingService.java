package tn.exploretunisia.booking.booking.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.BookingResponse;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.BookingStatusHistoryResponse;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CreateBookingRequest;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.ParticipantResponse;
import tn.exploretunisia.booking.booking.adapter.out.persistence.BookingCancellationRepository;
import tn.exploretunisia.booking.booking.adapter.out.persistence.BookingParticipantRepository;
import tn.exploretunisia.booking.booking.adapter.out.persistence.BookingRepository;
import tn.exploretunisia.booking.booking.adapter.out.persistence.BookingStatusHistoryRepository;
import tn.exploretunisia.booking.booking.application.event.BookingEventPayload;
import tn.exploretunisia.booking.booking.application.event.BookingEventTypes;
import tn.exploretunisia.booking.booking.domain.Booking;
import tn.exploretunisia.booking.booking.domain.BookingCancellation;
import tn.exploretunisia.booking.booking.domain.BookingDomainException;
import tn.exploretunisia.booking.booking.domain.BookingParticipant;
import tn.exploretunisia.booking.booking.domain.BookingStatus;
import tn.exploretunisia.booking.booking.domain.BookingStatusHistory;
import tn.exploretunisia.booking.booking.domain.SoldOutException;
import tn.exploretunisia.booking.schedule.adapter.out.persistence.ActivityScheduleRepository;
import tn.exploretunisia.booking.schedule.application.SessionEvents;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;
import tn.exploretunisia.booking.schedule.domain.ScheduleStatus;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.web.CorrelationIdFilter;
import tn.exploretunisia.commons.web.PageResponse;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Booking use cases. Capacity correctness depends on the conditional SQL reservation in
 * {@link ActivityScheduleRepository}; no database transaction is ever held across an
 * external call.
 */
@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);
    private static final String AGGREGATE_TYPE = "Booking";

    private final BookingRepository bookings;
    private final BookingParticipantRepository participants;
    private final BookingStatusHistoryRepository history;
    private final BookingCancellationRepository cancellations;
    private final ActivityScheduleRepository schedules;
    private final SessionEvents sessionEvents;
    private final OutboxRecorder outbox;
    private final Clock clock;
    private final Duration holdDuration;

    public BookingService(BookingRepository bookings,
                          BookingParticipantRepository participants,
                          BookingStatusHistoryRepository history,
                          BookingCancellationRepository cancellations,
                          ActivityScheduleRepository schedules,
                          SessionEvents sessionEvents,
                          OutboxRecorder outbox,
                          Clock clock,
                          @Value("${etx.booking.hold-duration:PT15M}") Duration holdDuration) {
        this.bookings = bookings;
        this.participants = participants;
        this.history = history;
        this.cancellations = cancellations;
        this.schedules = schedules;
        this.sessionEvents = sessionEvents;
        this.outbox = outbox;
        this.clock = clock;
        this.holdDuration = holdDuration;
    }

    @Transactional
    public BookingResponse create(UUID customerId, CreateBookingRequest request, String idempotencyKey) {
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            bookings.lockIdempotencyKey(customerId + ":" + idempotencyKey);
            Optional<Booking> existing = bookings.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey);
            if (existing.isPresent()) {
                requireSameRequest(existing.get(), request);
                return detail(existing.get(), true);
            }
        }

        Instant now = Instant.now(clock);
        ActivitySchedule schedule = schedules.findById(request.scheduleId())
                .orElseThrow(() -> new ResourceNotFoundException("Schedule", request.scheduleId()));
        if (!schedule.isOpen()) {
            throw new BookingDomainException("Schedule is not open for booking");
        }
        if (schedule.getStartAt().isBefore(now)) {
            throw new BookingDomainException("Schedule start time is in the past");
        }

        int count = request.participants().size();
        int reserved = schedules.reserveCapacity(schedule.getId(), count, ScheduleStatus.OPEN, now);
        if (reserved == 0) {
            throw new SoldOutException(schedule.getId());
        }
        sessionEvents.changed(schedule.getId());

        Booking booking = Booking.createHold(customerId, schedule, count, now, now.plus(holdDuration),
                blank(idempotencyKey));
        save(booking);

        List<BookingParticipant> savedParticipants = request.participants().stream()
                .map(p -> BookingParticipant.of(booking.getId(), p.fullName(), p.ageGroup()))
                .toList();
        participants.saveAll(savedParticipants);

        recordHistory(booking.getId(), null, BookingStatus.PENDING_PAYMENT, customerId.toString(), "created");
        publish(BookingEventTypes.BOOKING_CREATED, booking, null);
        return detail(booking, true);
    }

    @Transactional(readOnly = true)
    public BookingResponse getForCustomer(UUID bookingId, UUID customerId) {
        Booking booking = require(bookingId);
        if (!booking.isOwnedBy(customerId)) {
            throw new ResourceNotFoundException("Booking", bookingId);
        }
        return detail(booking, true);
    }

    @Transactional(readOnly = true)
    public BookingResponse getForProvider(UUID bookingId, UUID providerId) {
        Booking booking = require(bookingId);
        if (!booking.belongsToProvider(providerId)) {
            throw new ResourceNotFoundException("Booking", bookingId);
        }
        return detail(booking, true);
    }

    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> listMine(UUID customerId, Pageable pageable) {
        Page<Booking> page = bookings.findByCustomerIdOrderByCreatedAtDesc(customerId, pageable);
        return PageResponse.of(page.getContent().stream().map(b -> detail(b, false)).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> listForProvider(UUID providerId, Pageable pageable) {
        Page<Booking> page = bookings.findByProviderIdOrderByCreatedAtDesc(providerId, pageable);
        return PageResponse.of(page.getContent().stream().map(b -> detail(b, false)).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }

    @Transactional
    public BookingResponse requestCancellation(UUID bookingId, UUID customerId, String reason) {
        Booking booking = require(bookingId);
        if (!booking.isOwnedBy(customerId)) {
            throw new ResourceNotFoundException("Booking", bookingId);
        }
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            return detail(booking, true); // idempotent
        }
        if (!booking.getStatus().canTransitionTo(BookingStatus.CANCELLED)) {
            throw new BookingDomainException("Booking in state " + booking.getStatus() + " cannot be cancelled");
        }
        BookingStatus before = booking.getStatus();
        booking.cancel(Instant.now(clock));
        save(booking);
        if (before.holdsCapacity()) {
            releaseCapacity(booking);
        }
        cancellations.save(BookingCancellation.of(bookingId, customerId.toString(), reason, Instant.now(clock)));
        recordHistory(bookingId, before, booking.getStatus(), customerId.toString(), reason);
        publish(BookingEventTypes.BOOKING_CANCELLED, booking, reason);
        return detail(booking, true);
    }

    /** Invoked by the payment service (or an admin) once a payment is verified. */
    @Transactional
    public BookingResponse confirm(UUID bookingId, String reason) {
        Booking booking = require(bookingId);
        if (booking.getStatus() == BookingStatus.CONFIRMED || booking.getStatus() == BookingStatus.COMPLETED) {
            return detail(booking, true); // repeated event: this booking was already paid
        }
        BookingStatus before = booking.getStatus();
        if (before != BookingStatus.PENDING_PAYMENT) {
            // The provider captured money after the booking could no longer be honoured
            // (hold expired, cancelled or already failed). Keep the booking truth and ask
            // payment-service for a refund; never silently swallow the payment event.
            String refundReason = "late verified payment for " + before + " booking";
            log.warn("Booking {} is {} but payment succeeded; requesting refund", bookingId, before);
            recordHistory(bookingId, before, before, "system", refundReason);
            publish(BookingEventTypes.BOOKING_REFUND_REQUIRED, booking, refundReason);
            return detail(booking, true);
        }
        booking.confirm(Instant.now(clock));
        save(booking);
        recordHistory(bookingId, before, booking.getStatus(), "system", reason);
        publish(BookingEventTypes.BOOKING_CONFIRMED, booking, reason);
        return detail(booking, true);
    }

    /** Invoked when the payment service reports a definitively failed payment. */
    @Transactional
    public BookingResponse failPayment(UUID bookingId, String reason) {
        Booking booking = require(bookingId);
        if (booking.getStatus() == BookingStatus.PAYMENT_FAILED) {
            return detail(booking, true); // idempotent
        }
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
            return detail(booking, true); // late/duplicate event: keep the authoritative state
        }
        booking.failPayment(Instant.now(clock));
        save(booking);
        releaseCapacity(booking);
        recordHistory(bookingId, BookingStatus.PENDING_PAYMENT, BookingStatus.PAYMENT_FAILED, "system", reason);
        publish(BookingEventTypes.BOOKING_PAYMENT_FAILED, booking, reason);
        return detail(booking, true);
    }

    @Transactional
    public BookingResponse markCompleted(UUID bookingId, UUID providerId) {
        Booking booking = require(bookingId);
        if (!booking.belongsToProvider(providerId)) {
            throw new ResourceNotFoundException("Booking", bookingId);
        }
        ActivitySchedule schedule = schedules.findById(booking.getScheduleId())
                .orElseThrow(() -> new ResourceNotFoundException("Schedule", booking.getScheduleId()));
        // Completing ends the traveler's right to cancel, so it must wait for the activity.
        if (schedule.getEndAt().isAfter(Instant.now(clock))) {
            throw new BookingDomainException("The activity has not ended yet");
        }
        BookingStatus before = booking.getStatus();
        booking.complete(Instant.now(clock));
        save(booking);
        recordHistory(bookingId, before, booking.getStatus(), providerId.toString(), "completed");
        publish(BookingEventTypes.BOOKING_COMPLETED, booking, null);
        return detail(booking, true);
    }

    /**
     * Expires reservations whose payment hold elapsed, releasing capacity. Idempotent:
     * a hold can only be expired once because the status guard prevents re-processing.
     *
     * @return number of holds expired in this batch
     */
    @Transactional
    public int expireDueHolds() {
        Instant now = Instant.now(clock);
        List<Booking> due = bookings.findTop100ByStatusAndHoldExpiresAtBeforeOrderByHoldExpiresAtAsc(
                BookingStatus.PENDING_PAYMENT, now);
        for (Booking booking : due) {
            booking.expire(now);
            save(booking);
            releaseCapacity(booking);
            recordHistory(booking.getId(), BookingStatus.PENDING_PAYMENT, BookingStatus.EXPIRED, "system",
                    "hold expired");
            publish(BookingEventTypes.BOOKING_EXPIRED, booking, "hold expired");
        }
        return due.size();
    }

    private void releaseCapacity(Booking booking) {
        schedules.releaseCapacity(booking.getScheduleId(), booking.getParticipantsCount(), Instant.now(clock));
        sessionEvents.changed(booking.getScheduleId());
    }

    private void requireSameRequest(Booking existing, CreateBookingRequest request) {
        List<String> before = participants.findByBookingId(existing.getId()).stream()
                .map(BookingService::identity).sorted().toList();
        List<String> now = request.participants().stream()
                .map(p -> identity(BookingParticipant.of(existing.getId(), p.fullName(), p.ageGroup()))).sorted().toList();
        if (!existing.getScheduleId().equals(request.scheduleId()) || !before.equals(now)) {
            throw BookingDomainException.idempotencyKeyReused();
        }
    }

    private static String identity(BookingParticipant participant) {
        return participant.getAgeGroup() + ":" + participant.getFullName();
    }

    private Booking require(UUID bookingId) {
        return bookings.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));
    }

    private void save(Booking booking) {
        try {
            bookings.saveAndFlush(booking);
        } catch (OptimisticLockingFailureException ex) {
            throw new BookingDomainException("Booking was modified concurrently; please retry");
        }
    }

    private BookingResponse detail(Booking booking, boolean includeHistory) {
        List<ParticipantResponse> participantResponses = participants.findByBookingId(booking.getId()).stream()
                .map(ParticipantResponse::from)
                .toList();
        List<BookingStatusHistoryResponse> statusHistory = includeHistory
                ? history.findByBookingIdOrderByChangedAtAsc(booking.getId()).stream()
                .map(BookingStatusHistoryResponse::from).toList()
                : null;
        return BookingResponse.of(booking, participantResponses, statusHistory);
    }

    private void recordHistory(UUID bookingId, BookingStatus from, BookingStatus to, String actor, String reason) {
        history.save(BookingStatusHistory.record(bookingId, from, to, actor, reason, Instant.now(clock)));
    }

    private void publish(String eventType, Booking booking, String reason) {
        outbox.record(AGGREGATE_TYPE, booking.getId().toString(),
                EventEnvelope.of(eventType, 1, booking.getId().toString(), MDC.get(CorrelationIdFilter.MDC_KEY),
                        BookingEventPayload.of(booking, reason)));
    }

    private static String blank(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
