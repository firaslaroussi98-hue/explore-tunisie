package tn.exploretunisia.booking.booking.application;

import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.BookingResponse;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CancellationRequest;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CreateBookingRequest;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.ParticipantRequest;
import tn.exploretunisia.booking.booking.adapter.out.persistence.BookingCancellationRepository;
import tn.exploretunisia.booking.booking.adapter.out.persistence.BookingParticipantRepository;
import tn.exploretunisia.booking.booking.adapter.out.persistence.BookingRepository;
import tn.exploretunisia.booking.booking.adapter.out.persistence.BookingStatusHistoryRepository;
import tn.exploretunisia.booking.booking.domain.Booking;
import tn.exploretunisia.booking.booking.domain.BookingDomainException;
import tn.exploretunisia.booking.booking.domain.BookingParticipant;
import tn.exploretunisia.booking.booking.domain.BookingStatus;
import tn.exploretunisia.booking.booking.domain.ParticipantAgeGroup;
import tn.exploretunisia.booking.booking.domain.SoldOutException;
import tn.exploretunisia.booking.schedule.adapter.out.persistence.ActivityScheduleRepository;
import tn.exploretunisia.booking.schedule.application.SessionEvents;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;
import tn.exploretunisia.booking.schedule.domain.ScheduleStatus;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.event.EventEnvelope;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock private BookingRepository bookings;
    @Mock private BookingParticipantRepository participants;
    @Mock private BookingStatusHistoryRepository history;
    @Mock private BookingCancellationRepository cancellations;
    @Mock private ActivityScheduleRepository schedules;
    @Mock private SessionEvents sessionEvents;
    @Mock private OutboxRecorder outbox;

    private BookingService service;
    private final UUID customerId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        service = new BookingService(bookings, participants, history, cancellations, schedules, sessionEvents, outbox, clock,
                Duration.ofMinutes(15));
        lenient().when(participants.findByBookingId(any())).thenReturn(List.of());
        lenient().when(history.findByBookingIdOrderByChangedAtAsc(any())).thenReturn(List.of());
    }

    private ActivitySchedule schedule(int capacity) {
        return ActivitySchedule.open(UUID.randomUUID(), UUID.randomUUID(), "Boat trip",
                NOW.plusSeconds(3600), NOW.plusSeconds(7200), capacity, 50000L, "TND", NOW);
    }

    private CreateBookingRequest request(UUID scheduleId, int count) {
        List<ParticipantRequest> ps = java.util.stream.IntStream.range(0, count)
                .mapToObj(i -> new ParticipantRequest("Person " + i, ParticipantAgeGroup.ADULT))
                .toList();
        return new CreateBookingRequest(scheduleId, ps);
    }

    @Test
    void createsHoldWhenCapacityAvailable() {
        ActivitySchedule schedule = schedule(10);
        UUID scheduleId = schedule.getId();
        when(schedules.findById(scheduleId)).thenReturn(Optional.of(schedule));
        when(schedules.reserveCapacity(eq(scheduleId), eq(2), eq(ScheduleStatus.OPEN), any())).thenReturn(1);
        when(bookings.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse response = service.create(customerId, request(scheduleId, 2), null);

        assertThat(response.status()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        assertThat(response.totalAmount()).isEqualTo(100_000L);
        assertThat(response.holdExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
        verify(outbox).record(eq("Booking"), any(), any(EventEnvelope.class));
    }

    @Test
    void rejectsWhenCapacityReservationFails() {
        ActivitySchedule schedule = schedule(1);
        UUID scheduleId = schedule.getId();
        when(schedules.findById(scheduleId)).thenReturn(Optional.of(schedule));
        when(schedules.reserveCapacity(eq(scheduleId), anyInt(), eq(ScheduleStatus.OPEN), any())).thenReturn(0);

        assertThatThrownBy(() -> service.create(customerId, request(scheduleId, 1), null))
                .isInstanceOf(SoldOutException.class);
        verify(outbox, never()).record(any(), any(), any());
    }

    @Test
    void cancellationReleasesCapacity() {
        ActivitySchedule schedule = schedule(5);
        Booking booking = Booking.createHold(customerId, schedule, 2, NOW, NOW.plusSeconds(900), null);
        when(bookings.findById(booking.getId())).thenReturn(Optional.of(booking));
        when(bookings.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(schedules.releaseCapacity(eq(schedule.getId()), eq(2), any())).thenReturn(1);

        BookingResponse response = service.requestCancellation(booking.getId(), customerId, "changed plans");

        assertThat(response.status()).isEqualTo(BookingStatus.CANCELLED);
        verify(schedules).releaseCapacity(eq(schedule.getId()), eq(2), any());
        verify(cancellations).save(any());
    }

    @Test
    void expiringHoldsReleasesCapacityAndMarksExpired() {
        ActivitySchedule schedule = schedule(5);
        Booking booking = Booking.createHold(customerId, schedule, 1, NOW.minusSeconds(3600),
                NOW.minusSeconds(60), null);
        when(bookings.findTop100ByStatusAndHoldExpiresAtBeforeOrderByHoldExpiresAtAsc(
                eq(BookingStatus.PENDING_PAYMENT), any())).thenReturn(List.of(booking));
        when(bookings.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        int expired = service.expireDueHolds();

        assertThat(expired).isEqualTo(1);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.EXPIRED);
        verify(schedules).releaseCapacity(eq(schedule.getId()), eq(1), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void latePaymentAfterExpiryRequestsRefundInsteadOfConfirming() {
        ActivitySchedule schedule = schedule(5);
        Booking booking = Booking.createHold(customerId, schedule, 1, NOW.minusSeconds(3600),
                NOW.minusSeconds(60), null);
        booking.expire(NOW);
        when(bookings.findById(booking.getId())).thenReturn(Optional.of(booking));

        BookingResponse response = service.confirm(booking.getId(), "payment succeeded");

        assertThat(response.status()).isEqualTo(BookingStatus.EXPIRED);
        verify(bookings, never()).saveAndFlush(any());
        ArgumentCaptor<EventEnvelope<?>> event = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(outbox).record(eq("Booking"), eq(booking.getId().toString()), event.capture());
        assertThat(event.getValue().eventType()).isEqualTo("booking.refund-required.v1");
    }

    @Test
    void idempotencyKeyReturnsExistingBookingWithoutReservingAgain() {
        ActivitySchedule schedule = schedule(5);
        Booking existing = Booking.createHold(customerId, schedule, 1, NOW, NOW.plusSeconds(900), "key-1");
        when(bookings.findByCustomerIdAndIdempotencyKey(customerId, "key-1")).thenReturn(Optional.of(existing));
        when(participants.findByBookingId(existing.getId())).thenReturn(
                List.of(BookingParticipant.of(existing.getId(), "Person 0", ParticipantAgeGroup.ADULT)));

        BookingResponse response = service.create(customerId, request(schedule.getId(), 1), "key-1");

        assertThat(response.id()).isEqualTo(existing.getId());
        verify(schedules, never()).reserveCapacity(any(), anyInt(), any(), any());
    }

    @Test
    void aRepeatedPaymentEventNeverRefundsACompletedBooking() {
        Booking booking = Booking.createHold(customerId, schedule(5), 1, NOW, NOW.plusSeconds(900), null);
        booking.confirm(NOW);
        booking.complete(NOW);
        when(bookings.findById(booking.getId())).thenReturn(Optional.of(booking));

        service.confirm(booking.getId(), "payment succeeded");

        verify(outbox, never()).record(any(), any(), any());
    }

    @Test
    void aBookingCannotBeCompletedBeforeTheActivityEnds() {
        ActivitySchedule schedule = schedule(5);
        Booking booking = Booking.createHold(customerId, schedule, 1, NOW, NOW.plusSeconds(900), null);
        booking.confirm(NOW);
        when(bookings.findById(booking.getId())).thenReturn(Optional.of(booking));
        lenient().when(schedules.findById(schedule.getId())).thenReturn(Optional.of(schedule));

        assertThatThrownBy(() -> service.markCompleted(booking.getId(), schedule.getProviderId()))
                .isInstanceOf(BookingDomainException.class);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void aBookingCanBeCompletedOnceTheActivityEnded() {
        ActivitySchedule schedule = ActivitySchedule.open(UUID.randomUUID(), UUID.randomUUID(), "Boat trip",
                NOW.minusSeconds(7200), NOW, 5, 50000L, "TND", NOW.minusSeconds(9000));
        Booking booking = Booking.createHold(customerId, schedule, 1, NOW, NOW.plusSeconds(900), null);
        booking.confirm(NOW);
        when(bookings.findById(booking.getId())).thenReturn(Optional.of(booking));
        lenient().when(schedules.findById(schedule.getId())).thenReturn(Optional.of(schedule));

        assertThat(service.markCompleted(booking.getId(), schedule.getProviderId()).status())
                .isEqualTo(BookingStatus.COMPLETED);
    }

    @Test
    void aCancellationReasonTooLongForTheRefundIsRefused() {
        var validator = Validation.buildDefaultValidatorFactory().getValidator();

        assertThat(validator.validate(new CancellationRequest("x".repeat(501)))).isNotEmpty();
        assertThat(validator.validate(new CancellationRequest("x".repeat(500)))).isEmpty();
        assertThat(validator.validate(new CancellationRequest(null))).isEmpty();
    }
}
