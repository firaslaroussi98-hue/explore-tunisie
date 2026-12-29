package tn.exploretunisia.booking.booking.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;
import tn.exploretunisia.booking.activity.adapter.out.persistence.ActivityCopies;
import tn.exploretunisia.booking.activity.domain.ActivityCopy;
import tn.exploretunisia.booking.activity.domain.ActivityNotAvailableException;
import tn.exploretunisia.booking.activity.domain.PickupPlace;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.BookingResponse;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CreateBookingRequest;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.ProviderBookingResponse;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.SupportBookingResponse;
import tn.exploretunisia.booking.booking.adapter.out.persistence.BookingCancellationRepository;
import tn.exploretunisia.booking.booking.adapter.out.persistence.BookingRepository;
import tn.exploretunisia.booking.booking.adapter.out.persistence.BookingStatusHistoryRepository;
import tn.exploretunisia.booking.booking.domain.Booking;
import tn.exploretunisia.booking.booking.domain.BookingCancellation;
import tn.exploretunisia.booking.booking.domain.BookingDomainException;
import tn.exploretunisia.booking.booking.domain.BookingStatus;
import tn.exploretunisia.booking.booking.domain.CancelledBy;
import tn.exploretunisia.booking.booking.domain.Pickup;
import tn.exploretunisia.booking.booking.domain.BookingStatusHistory;
import tn.exploretunisia.booking.customer.adapter.out.persistence.CustomerClosures;
import tn.exploretunisia.booking.partner.application.Referrals;
import tn.exploretunisia.booking.schedule.adapter.out.persistence.ActivityScheduleRepository;
import tn.exploretunisia.booking.schedule.application.SessionEvents;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;
import tn.exploretunisia.booking.provider.adapter.out.persistence.ProviderPauses;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.event.ProcessedEvents;
import tn.exploretunisia.commons.web.PageResponse;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Booking use cases. Places are taken by the conditional SQL update in {@link ActivityScheduleRepository}.
 * A new booking first locks its customer, its provider and the hotel that sent the traveler. Whatever changes a booking locks its session and then the booking, so two changes at the same
 * moment happen one after the other and never wait for each other in a circle.
 */
@Service
public class BookingService {

    private static final Duration PAUSE = Duration.ofDays(1);
    private static final Duration QUICK_CHANGE_OF_MIND = Duration.ofMinutes(5);

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);
    private static final String SYSTEM = "system";
    private static final List<BookingStatus> ALIVE = List.of(BookingStatus.PENDING_PAYMENT, BookingStatus.CONFIRMED);
    private static final Limit BATCH = Limit.of(100);

    private final BookingRepository bookings;
    private final BookingStatusHistoryRepository history;
    private final BookingCancellationRepository cancellations;
    private final ActivityScheduleRepository schedules;
    private final ActivityCopies activities;
    private final CancellationPolicies policies;
    private final CurrentPrincipal principal;
    private final AuditRecorder audit;
    private final SessionEvents sessionEvents;
    private final BookingEvents events;
    private final DatesInDoubt datesInDoubt;
    private final CustomerClosures closures;
    private final ProviderPauses providers;
    private final Referrals referrals;
    private final ProcessedEvents processed;
    private final TransactionOperations transaction;
    private final Clock clock;
    private final Duration holdDuration;
    private final int maxHolds;
    private final int maxUnpaid;
    private final Duration completesAfter;

    BookingService(BookingRepository bookings, BookingStatusHistoryRepository history,
                          BookingCancellationRepository cancellations, ActivityScheduleRepository schedules,
                          ActivityCopies activities, CancellationPolicies policies, CurrentPrincipal principal,
                          AuditRecorder audit, SessionEvents sessionEvents, BookingEvents events, DatesInDoubt datesInDoubt,
                          CustomerClosures closures,
                          ProviderPauses providers, Referrals referrals, ProcessedEvents processed, TransactionOperations transaction, Clock clock,
                          @Value("${etx.booking.hold-duration:PT15M}") Duration holdDuration,
                          @Value("${etx.booking.max-holds-per-person:3}") int maxHolds,
                          @Value("${etx.booking.max-unpaid-per-day:3}") int maxUnpaid,
                          @Value("${etx.booking.completes-after:PT24H}") Duration completesAfter) {
        this.bookings = bookings;
        this.history = history;
        this.cancellations = cancellations;
        this.schedules = schedules;
        this.activities = activities;
        this.policies = policies;
        this.principal = principal;
        this.audit = audit;
        this.sessionEvents = sessionEvents;
        this.events = events;
        this.datesInDoubt = datesInDoubt;
        this.closures = closures;
        this.providers = providers;
        this.referrals = referrals;
        this.processed = processed;
        this.transaction = transaction;
        this.clock = clock;
        this.holdDuration = holdDuration;
        this.maxHolds = maxHolds;
        this.maxUnpaid = maxUnpaid;
        this.completesAfter = completesAfter;
    }

    @Transactional
    public BookingResponse create(UUID customerId, CreateBookingRequest request, String idempotencyKey) {
        bookings.lockCustomer(customerId);
        Optional<Booking> existing = bookings.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey);
        if (existing.isPresent()) {
            requireSameRequest(existing.get(), request);
            return BookingResponse.of(existing.get());
        }
        if (closures.isStopped(customerId)) {
            throw BookingDomainException.accountClosed();
        }
        if (bookings.countByCustomerIdAndStatus(customerId, BookingStatus.PENDING_PAYMENT) >= maxHolds) {
            throw BookingDomainException.tooManyHolds();
        }
        Instant now = Instant.now(clock);
        List<Instant> unpaid = bookings.unpaidSince(customerId, QUICK_CHANGE_OF_MIND.toSeconds(), now.minus(PAUSE), maxUnpaid);
        if (unpaid.size() >= maxUnpaid) {
            throw BookingDomainException.paused(unpaid.getLast().plus(PAUSE));
        }

        ActivitySchedule session = schedules.findById(request.scheduleId())
                .orElseThrow(() -> new ResourceNotFoundException("Schedule", request.scheduleId()));
        providers.share(session.getProviderId());
        ActivityCopy activity = activities.find(session.getActivityId()).filter(one -> one.isBookable(session.length()))
                .orElseThrow(() -> new ActivityNotAvailableException(session.getActivityId()));
        Booking hold = Booking.createHold(customerId, session, activity,
                policies.of(activity.cancellationPolicy()), request.travelers(), request.language(), now, now.plus(holdDuration),
                idempotencyKey);
        hold.fetchAt(offered(request.wantedPickup(), activity), now);
        referrals.find(request.partnerCode(), customerId).ifPresent(hold::broughtBy);
        if (hold.getTotalAmount() != request.totalAmount()) {
            throw BookingDomainException.priceChanged(hold.getTotalAmount(), hold.getTotalCurrency());
        }
        if (!request.sawTheRuleOf(hold)) {
            throw BookingDomainException.policyChanged();
        }
        if (schedules.reserveCapacity(session.getId(), hold.getParticipantsCount(), activity.maxParticipants(), now) == 0) {
            ActivitySchedule current = schedules.findById(session.getId()).orElseThrow();
            throw current.acceptsBookings(now) ? BookingDomainException.soldOut(
                    activity.placesLeft(current.getCapacity(), current.getReserved()))
                    : BookingDomainException.closed();
        }
        sessionEvents.changed(session.getId());

        Booking booking = bookings.saveAndFlush(hold);
        record(booking, null, customerId.toString(), "created");
        events.publish(BookingEvents.CREATED, booking, null);
        return BookingResponse.of(booking);
    }

    private static Pickup offered(Pickup wanted, ActivityCopy activity) {
        if (wanted != null && !activity.pickup().contains(new PickupPlace(wanted.place(), wanted.minutesBefore()))) {
            throw BookingDomainException.pickupChanged();
        }
        return wanted;
    }

    /** @param wanted null to come to the meeting point instead */
    @Transactional
    public BookingResponse changePickup(UUID bookingId, UUID customerId, Pickup wanted) {
        Booking booking = lock(bookingId, one -> one.isOwnedBy(customerId));
        Instant now = Instant.now(clock);
        if (pickupOpenUntil(booking, now) == null) {
            throw BookingDomainException.pickupClosed();
        }
        // Also while the activity is suspended: the booking still counts.
        ActivityCopy activity = activities.find(booking.getActivityId())
                .orElseThrow(() -> new ActivityNotAvailableException(booking.getActivityId()));
        booking.fetchAt(offered(wanted, activity), now);
        return view(bookings.saveAndFlush(booking));
    }

    @Transactional(readOnly = true)
    public BookingResponse getForCustomer(UUID bookingId, UUID customerId) {
        return view(bookings.findById(bookingId).filter(booking -> booking.isOwnedBy(customerId))
                .orElseThrow(() -> notFound(bookingId)));
    }

    @Transactional(readOnly = true)
    public ProviderBookingResponse getForProvider(UUID bookingId, UUID providerId) {
        return forProvider(bookings.findById(bookingId)
                .filter(booking -> booking.belongsToProvider(providerId)).orElseThrow(() -> notFound(bookingId)));
    }

    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> listMine(UUID customerId, Pageable pageable) {
        return page(bookings.findByCustomerIdOrderByCreatedAtDesc(customerId, pageable), BookingResponse::of);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProviderBookingResponse> listForProvider(UUID providerId, Pageable pageable) {
        Page<Booking> found = bookings.findByProviderIdOrderByCreatedAtDesc(providerId, pageable);
        return page(found, forProvider(found.getContent()));
    }

    @Transactional(readOnly = true)
    public List<ProviderBookingResponse> listOfSession(UUID scheduleId, UUID providerId) {
        schedules.findById(scheduleId).filter(session -> session.belongsTo(providerId))
                .orElseThrow(() -> new ResourceNotFoundException("Schedule", scheduleId));
        List<Booking> found = bookings.findByScheduleIdOrderByCreatedAtAsc(scheduleId);
        return found.stream().map(forProvider(found)).toList();
    }

    /** @param expectedRefund what the traveler was told comes back; it must still be true for a paid booking */
    @Transactional
    public BookingResponse requestCancellation(UUID bookingId, UUID customerId, Long expectedRefund, String reason) {
        Booking booking = lock(bookingId, one -> one.isOwnedBy(customerId));
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            return view(booking); // asked twice
        }
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT && booking.getStatus() != BookingStatus.CONFIRMED) {
            throw BookingDomainException.illegalTransition(booking.getStatus(), BookingStatus.CANCELLED);
        }
        Instant now = Instant.now(clock);
        Long refund = null;
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            if (!booking.getSessionStartAt().isAfter(now)) {
                throw BookingDomainException.tooLateToCancel();
            }
            refund = sameRefund(booking, booking.refundAt(now), expectedRefund);
        }
        return view(cancel(booking, CancelledBy.TRAVELER, customerId, reason, refund, now));
    }

    private static long sameRefund(Booking booking, long refund, Long expected) {
        if (expected == null || expected != refund) {
            throw BookingDomainException.refundChanged(refund, booking.getTotalCurrency());
        }
        return refund;
    }

    /** Everyone who paid gets everything back; a payment that still arrives does too. */
    @Transactional
    public void cancelSession(UUID scheduleId, UUID providerId, String reason) {
        ActivitySchedule session = schedules.lock(scheduleId).filter(one -> one.belongsTo(providerId))
                .orElseThrow(() -> new ResourceNotFoundException("Schedule", scheduleId));
        cancelSession(session, CancelledBy.PROVIDER, providerId, reason);
    }

    private void cancelSession(ActivitySchedule session, CancelledBy who, UUID by, String reason) {
        Instant now = Instant.now(clock);
        session.cancel(now);
        schedules.saveAndFlush(session);
        sessionEvents.changed(session.getId());
        for (BookingStatus status : ALIVE) {
            for (Booking booking : bookings.findByScheduleIdAndStatus(session.getId(), status)) {
                cancel(booking, who, by, reason, status == BookingStatus.CONFIRMED ? booking.getTotalAmount() : null, now);
            }
        }
    }

    public enum SupportRefund {
        /** What the traveler would get when cancelling now. */
        BY_RULE,
        FULL
    }

    @Transactional(readOnly = true)
    public SupportBookingResponse getForSupport(UUID bookingId) {
        return supportView(bookings.findById(bookingId).orElseThrow(() -> notFound(bookingId)));
    }

    /** Also after the start, for a provider who did not come, but not once the booking counts as completed. */
    @Transactional
    public SupportBookingResponse cancelBySupport(UUID bookingId, SupportRefund choice, Long expectedRefund, String reason) {
        Booking booking = lock(bookingId, one -> true);
        if (booking.isOwnedBy(principal.userId()) || principal.actsFor(booking.getProviderId())) {
            throw BookingDomainException.own();
        }
        if (!booking.getStatus().canTransitionTo(BookingStatus.CANCELLED)) {
            throw BookingDomainException.illegalTransition(booking.getStatus(), BookingStatus.CANCELLED);
        }
        Instant now = Instant.now(clock);
        Long refund = null;
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            refund = sameRefund(booking, choice == SupportRefund.FULL ? booking.getTotalAmount() : booking.refundAt(now), expectedRefund);
        }
        audit.record("BOOKING_CANCELLED", "Booking", bookingId, refund == null ? "not paid: " + reason
                : "%s, %d of %d %s back: %s".formatted(choice, refund, booking.getTotalAmount(), booking.getTotalCurrency(), reason));
        return supportView(cancel(booking, CancelledBy.SUPPORT, principal.userId(), reason, refund, now));
    }

    @Transactional
    public void cancelSessionBySupport(UUID scheduleId, String reason) {
        ActivitySchedule session = schedules.lock(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule", scheduleId));
        if (principal.actsFor(session.getProviderId())
                || bookings.existsByScheduleIdAndCustomerIdAndStatusIn(scheduleId, principal.userId(), ALIVE)) {
            throw BookingDomainException.own();
        }
        audit.record("SESSION_CANCELLED", "Session", scheduleId, reason);
        cancelSession(session, CancelledBy.SUPPORT, principal.userId(), reason);
    }

    /** A payment was verified. The event is remembered, so a repeated one changes nothing. */
    @Transactional
    public void paymentSucceeded(UUID eventId, UUID bookingId, String reason) {
        if (!processed.isNew(eventId)) {
            return;
        }
        // Like a new booking: first the customer, the provider and the hotel, then the session.
        UUID customer = bookings.findCustomerId(bookingId).orElseThrow(() -> notFound(bookingId));
        bookings.lockCustomer(customer);
        providers.share(bookings.findProviderId(bookingId).orElseThrow());
        referrals.shareOf(bookingId);
        Booking booking = lock(bookingId, one -> true);
        if (booking.getStatus().isPaid()) {
            return;
        }
        Instant now = Instant.now(clock);
        BookingStatus before = booking.getStatus();
        if (before == BookingStatus.PENDING_PAYMENT || before == BookingStatus.EXPIRED && !closures.isStopped(customer) && takePlacesAgain(booking, now)) {
            if (before == BookingStatus.EXPIRED && booking.getPartnerId() != null && !referrals.stillEarns(booking.getPartnerId(), customer)) {
                booking.broughtBy(null);
            }
            change(booking, SYSTEM, reason, BookingEvents.CONFIRMED, one -> one.confirm(now));
            datesInDoubt.confirmed(booking);
            return;
        }
        String refund = BookingRepository.LATE_PAYMENT + before;
        log.warn("Booking {} is {} but was paid: asking for a refund", bookingId, before);
        change(booking, SYSTEM, refund, BookingEvents.REFUND_REQUIRED, one -> one.touch(now));
    }

    /** One attempt failed. The places stay until the hold ends, so the traveler can try again. */
    @Transactional
    public void paymentFailed(UUID eventId, UUID bookingId, String reason) {
        if (processed.isNew(eventId)) {
            Booking booking = lock(bookingId, one -> true);
            record(booking, booking.getStatus(), SYSTEM, reason);
        }
    }

    @Transactional
    public ProviderBookingResponse markCompleted(UUID bookingId, UUID providerId) {
        return forProvider(finish(bookingId, providerId, BookingEvents.COMPLETED, Booking::complete,
                BookingStatus.COMPLETED));
    }

    /** The travelers did not come. */
    @Transactional
    public ProviderBookingResponse markNoShow(UUID bookingId, UUID providerId) {
        return forProvider(finish(bookingId, providerId, BookingEvents.NO_SHOW, Booking::markNoShow,
                BookingStatus.NO_SHOW));
    }

    /** Every booking has its own transaction: one that fails does not hold back the others. */
    public int expireDueHolds() {
        Instant now = Instant.now(clock);
        return each(bookings.findHoldsBefore(BookingStatus.PENDING_PAYMENT, now, BATCH), booking -> {
            if (booking.getStatus() == BookingStatus.PENDING_PAYMENT && booking.getHoldExpiresAt().isBefore(now)) {
                Booking expired = change(booking, SYSTEM, "hold expired", BookingEvents.EXPIRED, one -> one.expire(now));
                releasePlaces(expired, now);
            }
        });
    }

    /** The provider forgot to say how it went: a day later the booking counts as completed. */
    public int completeEndedBookings() {
        Instant now = Instant.now(clock);
        return each(bookings.findEndedBefore(BookingStatus.CONFIRMED, now.minus(completesAfter), BATCH), booking -> {
            if (booking.getStatus() == BookingStatus.CONFIRMED) {
                change(booking, SYSTEM, "completed automatically", BookingEvents.COMPLETED, one -> one.complete(now));
            }
        });
    }

    private int each(List<UUID> ids, Consumer<Booking> action) {
        int done = 0;
        for (UUID id : ids) {
            try {
                transaction.executeWithoutResult(status -> action.accept(lock(id, one -> true)));
                done++;
            } catch (RuntimeException ex) {
                log.error("Booking {} could not be changed, the next run tries again", id, ex);
            }
        }
        return done;
    }

    private Booking finish(UUID bookingId, UUID providerId, String event, BiConsumer<Booking, Instant> how,
                           BookingStatus target) {
        Booking booking = lock(bookingId, one -> one.belongsToProvider(providerId));
        if (booking.getStatus() == target) {
            return booking; // pressed twice
        }
        Instant now = Instant.now(clock);
        // It ends the traveler's right to cancel, so it must wait for the activity.
        if (booking.getSessionEndAt().isAfter(now)) {
            throw BookingDomainException.notEnded();
        }
        return change(booking, providerId.toString(), null, event, one -> how.accept(one, now));
    }

    /** @param refund null when nobody has paid yet */
    private Booking cancel(Booking booking, CancelledBy who, UUID by, String reason, Long refund, Instant now) {
        BookingStatus before = booking.getStatus();
        booking.cancel(now);
        Booking cancelled = bookings.saveAndFlush(booking);
        record(cancelled, before, by.toString(), reason);
        events.cancelled(cancelled, cancellations.saveAndFlush(
                BookingCancellation.of(booking.getId(), who, by.toString(), reason, refund, now)));
        releasePlaces(cancelled, now);
        return cancelled;
    }

    /** A late payment: only if the same places could still be booked by anybody. */
    private boolean takePlacesAgain(Booking booking, Instant now) {
        Optional<ActivityCopy> activity = activities.find(booking.getActivityId())
                .filter(one -> one.isBookable(Duration.between(booking.getSessionStartAt(), booking.getSessionEndAt())));
        if (activity.isEmpty() || schedules.reserveCapacity(booking.getScheduleId(), booking.getParticipantsCount(),
                activity.get().maxParticipants(), now) == 0) {
            return false;
        }
        sessionEvents.changed(booking.getScheduleId());
        return true;
    }

    private void releasePlaces(Booking booking, Instant now) {
        if (schedules.releaseCapacity(booking.getScheduleId(), booking.getParticipantsCount(), now) == 0) {
            throw new IllegalStateException("Session " + booking.getScheduleId() + " has fewer places taken than booked");
        }
        sessionEvents.changed(booking.getScheduleId());
    }

    /** The change, its history and its event, together. Returns the booking as it was saved. */
    private Booking change(Booking booking, String by, String reason, String event, Consumer<Booking> change) {
        BookingStatus before = booking.getStatus();
        change.accept(booking);
        Booking saved = bookings.saveAndFlush(booking);
        record(saved, before, by, reason);
        events.publish(event, saved, reason);
        return saved;
    }

    private BookingResponse view(Booking booking) {
        Instant now = Instant.now(clock);
        Instant pickupOpenUntil = pickupOpenUntil(booking, now);
        // The public page is gone while the activity or its provider is suspended, but somebody who booked can still choose.
        List<PickupPlace> places = pickupOpenUntil == null ? null : activities.find(booking.getActivityId()).map(ActivityCopy::pickup).orElse(List.of());
        return BookingResponse.of(booking, cancellations.findByBookingId(booking.getId()).orElse(null), pickupOpenUntil, places, now);
    }

    /** Null once nothing about the pickup can change any more. */
    private Instant pickupOpenUntil(Booking booking, Instant now) {
        if (!ALIVE.contains(booking.getStatus())) {
            return null;
        }
        Instant closes = schedules.findById(booking.getScheduleId()).orElseThrow().getBookingClosesAt();
        return closes.isAfter(now) ? closes : null;
    }

    private ProviderBookingResponse forProvider(Booking booking) {
        return forProvider(List.of(booking)).apply(booking);
    }

    private Function<Booking, ProviderBookingResponse> forProvider(List<Booking> all) {
        Set<UUID> left = closures.closedAmong(all.stream().map(Booking::getCustomerId).distinct().toList());
        return booking -> ProviderBookingResponse.of(booking, left.contains(booking.getCustomerId()));
    }

    private SupportBookingResponse supportView(Booking booking) {
        return SupportBookingResponse.of(booking, cancellations.findByBookingId(booking.getId()).orElse(null),
                schedules.findById(booking.getScheduleId()).orElseThrow(),
                bookings.countByScheduleIdAndStatus(booking.getScheduleId(), BookingStatus.CONFIRMED), Instant.now(clock));
    }

    private void record(Booking booking, BookingStatus before, String by, String reason) {
        history.save(BookingStatusHistory.record(booking.getId(), before, booking.getStatus(), by, reason, Instant.now(clock)));
    }

    /** Someone else's booking does not exist. */
    private Booking lock(UUID bookingId, Predicate<Booking> mayTouch) {
        UUID scheduleId = bookings.findScheduleId(bookingId).orElseThrow(() -> notFound(bookingId));
        schedules.lock(scheduleId).orElseThrow();
        return bookings.lock(bookingId).filter(mayTouch).orElseThrow(() -> notFound(bookingId));
    }

    private static void requireSameRequest(Booking existing, CreateBookingRequest request) {
        if (!existing.getScheduleId().equals(request.scheduleId()) || !existing.getTravelers().equals(request.travelers())
                || existing.getTotalAmount() != request.totalAmount()
                || !request.sawTheRuleOf(existing) || !Objects.equals(existing.getPickup(), request.wantedPickup())) {
            throw BookingDomainException.idempotencyKeyReused();
        }
    }

    private static <T> PageResponse<T> page(Page<Booking> page, Function<Booking, T> view) {
        return PageResponse.of(page.getContent().stream().map(view).toList(), page.getNumber(), page.getSize(),
                page.getTotalElements());
    }

    private static ResourceNotFoundException notFound(UUID bookingId) {
        return new ResourceNotFoundException("Booking", bookingId);
    }
}
