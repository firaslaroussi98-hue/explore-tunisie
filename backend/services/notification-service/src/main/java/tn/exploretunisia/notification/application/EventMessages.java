package tn.exploretunisia.notification.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.event.ProcessedEvents;
import tn.exploretunisia.notification.domain.BookingCopy;
import tn.exploretunisia.notification.domain.NotificationDetails;
import tn.exploretunisia.notification.domain.NotificationType;
import tn.exploretunisia.notification.domain.StaffProblem;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Decides who is told what about a fact. One event is told once, however often Kafka delivers it. */
@Service
@Transactional
public class EventMessages {

    private static final Logger log = LoggerFactory.getLogger(EventMessages.class);
    private static final String CONFIRMED = "CONFIRMED";

    /** @param occurredAt when it became true */
    public record Fact(UUID eventId, String type, Instant occurredAt) {
    }

    /** @param refund empty when nobody had paid */
    public record Money(long total, String currency, Long refund, String cancelledBy) {
    }

    private final NotificationService notifications;
    private final Copies copies;
    private final ProcessedEvents processed;
    private final StaffAlerts staff;
    private final Duration newsFor;
    private final Duration remindBefore;

    public EventMessages(NotificationService notifications, Copies copies, ProcessedEvents processed, StaffAlerts staff,
                         @Value("${etx.notification.news-for}") Duration newsFor,
                         @Value("${etx.notification.remind-before}") Duration remindBefore) {
        this.notifications = notifications;
        this.copies = copies;
        this.processed = processed;
        this.staff = staff;
        this.newsFor = newsFor;
        this.remindBefore = remindBefore;
    }

    public void bookingChanged(Fact fact, BookingCopy booking, Money money) {
        if (!processed.isNew(fact.eventId())) {
            return;
        }
        NotificationType doubt = switch (fact.type()) {
            case "booking.in-doubt.v1" -> NotificationType.BOOKING_IN_DOUBT;
            case "booking.back-on.v1" -> NotificationType.BOOKING_BACK_ON;
            default -> null;
        };
        if (doubt != null) {
            // The booking itself did not change. It may have been cancelled in the same moment.
            if (copies.booking(booking.bookingId()).map(BookingCopy::status).filter(status -> !CONFIRMED.equals(status)).isEmpty()) {
                tell(fact, booking, doubt, NotificationDetails.ofBooking(booking));
            }
            return;
        }
        // Who books in the last hours has just read the confirmation: no reminder.
        Instant remindAt = booking.startAt().minus(remindBefore);
        boolean remind = CONFIRMED.equals(booking.status()) && fact.occurredAt().isBefore(remindAt);
        if (!copies.save(booking, remind ? remindAt : null)) {
            log.info("Booking {} has changed again since event {}", booking.bookingId(), fact.eventId());
            return;
        }
        NotificationDetails details = NotificationDetails.ofBooking(booking);
        switch (fact.type()) {
            case "booking.confirmed.v1" -> {
                tell(fact, booking, NotificationType.BOOKING_CONFIRMED, details.withAmount(money.total(), money.currency()));
                tellProvider(fact, booking.providerId(), NotificationType.PROVIDER_BOOKING_CONFIRMED, details);
            }
            case "booking.cancelled.v1" -> {
                NotificationDetails cancelled = details.withCancelledBy(money.cancelledBy());
                tell(fact, booking, NotificationType.BOOKING_CANCELLED,
                        cancelled.withAmount(money.refund(), money.currency()));
                // A provider hears of a booking once it is paid, and knows what they cancelled themselves.
                if (money.refund() != null && !"PROVIDER".equals(money.cancelledBy())) {
                    tellProvider(fact, booking.providerId(), NotificationType.PROVIDER_BOOKING_CANCELLED, cancelled);
                }
            }
            case "booking.completed.v1" -> tell(fact, booking, NotificationType.REVIEW_REMINDER, details);
            default -> {
                // The rest is on the site.
            }
        }
    }

    /** @param amount what the event is about: the payment, or the refund */
    public void paymentChanged(Fact fact, UUID customerId, UUID bookingId, long amount, String currency) {
        StaffProblem forFinance = switch (fact.type()) {
            case "refund.failed.v1" -> StaffProblem.REFUND_TO_HANDLE;
            case "payment.reconciliation.required.v1" -> StaffProblem.PAYMENT_TO_CHECK;
            default -> null;
        };
        if (forFinance != null) {
            tellStaff(fact, forFinance);
            return;
        }
        NotificationType type = switch (fact.type()) {
            case "payment.succeeded.v1" -> NotificationType.PAYMENT_SUCCEEDED;
            case "payment.failed.v1" -> NotificationType.PAYMENT_FAILED;
            case "refund.completed.v1" -> NotificationType.REFUND_COMPLETED;
            default -> null; // on the site
        };
        if (type == null || !processed.isNew(fact.eventId())) {
            return;
        }
        // Bookings arrive on another topic. Without the copy the message only misses the title and the date.
        BookingCopy booking = copies.booking(bookingId).orElse(null);
        NotificationDetails details = booking == null ? NotificationDetails.ofUnknownBooking(bookingId)
                : NotificationDetails.ofBooking(booking);
        notifications.tell(customerId, type, booking == null ? null : booking.language(),
                details.withAmount(amount, currency), until(fact));
    }

    /** @param documentsUntil only of a reminder */
    public void providerChanged(Fact fact, UUID providerId, long version, UUID userId, Instant documentsUntil) {
        if (!processed.isNew(fact.eventId()) || !copies.saveProvider(providerId, version, userId)) {
            return;
        }
        NotificationType type = switch (fact.type()) {
            case "provider.approved.v1" -> NotificationType.PROVIDER_APPROVED;
            case "provider.application.rejected.v1" -> NotificationType.PROVIDER_REJECTED;
            case "provider.application.changes-requested.v1" -> NotificationType.PROVIDER_CHANGES_REQUESTED;
            case "provider.suspended.v1" -> NotificationType.PROVIDER_SUSPENDED;
            case "provider.reactivated.v1" -> NotificationType.PROVIDER_REACTIVATED;
            case "provider.name-accepted.v1" -> NotificationType.PROVIDER_NAME_ACCEPTED;
            case "provider.name-refused.v1" -> NotificationType.PROVIDER_NAME_REFUSED;
            case "provider.application.reminder.v1" -> NotificationType.PROVIDER_DOCUMENTS_REMINDER;
            case "provider.stays-approved.v1" -> NotificationType.PROVIDER_STAYS_APPROVED;
            case "provider.stays-rejected.v1" -> NotificationType.PROVIDER_STAYS_REJECTED;
            case "provider.stays-changes-requested.v1" -> NotificationType.PROVIDER_STAYS_CHANGES_REQUESTED;
            case "provider.stays-withdrawn.v1" -> NotificationType.PROVIDER_STAYS_WITHDRAWN;
            case "provider.stays-reminder.v1" -> NotificationType.PROVIDER_STAYS_REMINDER;
            default -> null; // they changed it themselves
        };
        if (type != null) {
            notifications.tell(userId, type, null, documentsUntil == null ? NotificationDetails.none()
                    : NotificationDetails.ofDeadline(documentsUntil), until(fact));
        }
    }

    public void partnerChanged(Fact fact, UUID userId) {
        NotificationType type = switch (fact.type()) {
            case "partner.accepted.v1" -> NotificationType.PARTNER_ACCEPTED;
            case "partner.refused.v1" -> NotificationType.PARTNER_REFUSED;
            case "partner.suspended.v1" -> NotificationType.PARTNER_SUSPENDED;
            case "partner.reactivated.v1" -> NotificationType.PARTNER_REACTIVATED;
            case "partner.payout-account-changed.v1" -> NotificationType.PARTNER_BANK_DETAILS_CHANGED;
            default -> null; // they closed the account themselves
        };
        if (type != null && processed.isNew(fact.eventId())) {
            notifications.tell(userId, type, null, NotificationDetails.none(), until(fact));
        }
    }

    public void bankDetailsChanged(Fact fact, UUID providerId) {
        if (processed.isNew(fact.eventId())) {
            tellProvider(fact, providerId, NotificationType.PROVIDER_BANK_DETAILS_CHANGED, NotificationDetails.none());
        }
    }

    public void activityChanged(Fact fact, UUID providerId, UUID activityId, String title) {
        NotificationType type = switch (fact.type()) {
            case "activity.published.v1", "activity.updated.v1" -> NotificationType.ACTIVITY_APPROVED;
            case "activity.rejected.v1" -> NotificationType.ACTIVITY_REJECTED;
            case "activity.suspended.v1" -> NotificationType.ACTIVITY_SUSPENDED;
            case "activity.reinstated.v1" -> NotificationType.ACTIVITY_REINSTATED;
            default -> null; // they archived it themselves
        };
        if (type != null && processed.isNew(fact.eventId())) {
            tellProvider(fact, providerId, type, NotificationDetails.ofActivity(activityId, title));
        }
    }

    /** The traveler sees the decision next to their booking; the provider can only learn it from us. */
    public void reviewChanged(Fact fact, UUID providerId, UUID activityId, String title) {
        if ("review.approved.v1".equals(fact.type()) && processed.isNew(fact.eventId())) {
            tellProvider(fact, providerId, NotificationType.PROVIDER_REVIEW_PUBLISHED,
                    NotificationDetails.ofActivity(activityId, title));
        }
    }

    /**
     * @param language of the page on which it was closed
     * @param until    how long it can be restored
     */
    public void accountChanged(Fact fact, UUID user, long version, String language, Instant until) {
        boolean restored = "account.restored.v1".equals(fact.type());
        if (!processed.isNew(fact.eventId()) || !copies.saveAccount(user, !restored, version)) {
            return;
        }
        switch (fact.type()) {
            case "account.closed.v1" -> notifications.sayGoodbye(user, language, NotificationDetails.ofDeadline(until), until(fact));
            case "account.erased.v1" -> notifications.forget(user);
            case "account.restored.v1" -> {
                // They asked for it and are told by whoever did it.
            }
            default -> throw new IllegalArgumentException("Unknown account event " + fact.type());
        }
    }

    /** Another service gave up an event. */
    public void somethingFailed(Fact fact) {
        tellStaff(fact, StaffProblem.EVENT_GIVEN_UP);
    }

    private void tellStaff(Fact fact, StaffProblem problem) {
        if (processed.isNew(fact.eventId())) {
            staff.report(problem);
        }
    }

    private void tell(Fact fact, BookingCopy booking, NotificationType type, NotificationDetails details) {
        notifications.tell(booking.customerId(), type, booking.language(), details, until(fact));
    }

    private void tellProvider(Fact fact, UUID providerId, NotificationType type, NotificationDetails details) {
        copies.userOf(providerId).ifPresentOrElse(
                user -> notifications.tell(user, type, null, details, until(fact)),
                () -> log.error("Nobody is told {}: provider {} was never announced", type, providerId));
    }

    private Instant until(Fact fact) {
        return fact.occurredAt().plus(newsFor);
    }
}
