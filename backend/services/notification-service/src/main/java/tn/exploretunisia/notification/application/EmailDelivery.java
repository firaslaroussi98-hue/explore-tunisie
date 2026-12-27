package tn.exploretunisia.notification.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;
import tn.exploretunisia.notification.application.RecipientContacts.Contact;
import tn.exploretunisia.notification.domain.Audience;
import tn.exploretunisia.notification.domain.BookingCopy;
import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationStatus;
import tn.exploretunisia.notification.domain.NotificationType;
import tn.exploretunisia.notification.domain.StaffProblem;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Sends the waiting emails one by one. Each is claimed in a short transaction, sent without any, and then marked. When the
 * mail server or identity-service is down, the run stops and the emails wait.
 */
@Component
@ConditionalOnProperty(name = "etx.email.enabled", havingValue = "true")
public class EmailDelivery {

    private static final Logger log = LoggerFactory.getLogger(EmailDelivery.class);
    private static final int BATCH = 100;
    /** Longer than all time limits of one email together. */
    private static final Duration LEASE = Duration.ofMinutes(5);

    private final NotificationRepository notifications;
    private final Copies copies;
    private final RecipientContacts contacts;
    private final EmailWriter writer;
    private final EmailSender sender;
    private final StaffAlerts staff;
    private final TransactionOperations transaction;
    private final Clock clock;

    public EmailDelivery(NotificationRepository notifications, Copies copies, RecipientContacts contacts,
                         EmailWriter writer, EmailSender sender, StaffAlerts staff, TransactionOperations transaction, Clock clock) {
        this.notifications = notifications;
        this.copies = copies;
        this.contacts = contacts;
        this.writer = writer;
        this.sender = sender;
        this.staff = staff;
        this.transaction = transaction;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${etx.notification.delivery-interval-ms}")
    public void sendWaiting() {
        for (int sent = 0; sent < BATCH; sent++) {
            Optional<Notification> next = claim();
            if (next.isEmpty() || !deliver(next.get())) {
                return;
            }
        }
    }

    private Optional<Notification> claim() {
        return transaction.execute(status -> {
            Instant now = Instant.now(clock);
            Optional<Notification> next = notifications.lockNextEmail(now);
            next.ifPresent(email -> email.claim(LEASE, now));
            return next;
        });
    }

    /** @return false when the next one would fail as well */
    private boolean deliver(Notification claimed) {
        UUID id = claimed.getId();
        try {
            if (Instant.now(clock).isAfter(claimed.getSendUntil())) {
                finish(id, (email, now) -> email.giveUp("Too late", now));
                return true;
            }
            if (isNoLongerTrue(claimed)) {
                finish(id, (email, now) -> email.skip("It is no longer true", now));
                return true;
            }
            Optional<Contact> contact = contacts.find(claimed.getRecipientId(),
                    claimed.getType() == NotificationType.ACCOUNT_CLOSED);
            if (contact.isEmpty()) {
                finish(id, (email, now) -> email.giveUp("The account has no verified address", now));
                log.warn("Email {} has nobody to go to", id);
                return true;
            }
            String language = claimed.getLanguage() != null ? claimed.getLanguage() : contact.get().language();
            Email email = writer.write(claimed.getType(), claimed.getDetails(), language);
            sender.send(contact.get().email(), email);
            finish(id, (sent, now) -> sent.markSent(email.subject(), email.text(), now));
            log.info("Sent email {}", id);
            return true;
        } catch (EmailSendException ex) {
            finish(id, (email, now) -> email.retryLater(ex.getMessage(), now));
            log.warn("Email {} waits: {}", id, ex.getMessage());
            return false;
        } catch (RuntimeException ex) {
            // Only its class: the message could repeat an address.
            finish(id, (email, now) -> email.retryLater(ex.getClass().getSimpleName(), now));
            log.error("Email {} failed: {}", id, ex.getClass().getName());
            return true;
        }
    }

    private boolean isNoLongerTrue(Notification email) {
        return switch (email.getType()) {
            case BOOKING_REMINDER -> !"CONFIRMED".equals(bookingStatus(email));
            // It waited while the mail server was down, and the cancellation may already be sent.
            case BOOKING_CONFIRMED, PROVIDER_BOOKING_CONFIRMED, BOOKING_IN_DOUBT, BOOKING_BACK_ON -> "CANCELLED".equals(bookingStatus(email));
            case ACCOUNT_CLOSED -> !copies.isClosed(email.getRecipientId());
            default -> false;
        };
    }

    /** @return null when the booking is not known */
    private String bookingStatus(Notification email) {
        return copies.booking(email.getDetails().bookingId()).map(BookingCopy::status).orElse(null);
    }

    private void finish(UUID id, BiConsumer<Notification, Instant> change) {
        transaction.executeWithoutResult(status ->
                notifications.findById(id)
                        // Meanwhile the account was closed, and nobody writes to it any more.
                        .filter(Notification::isPending).ifPresent(email -> {
                            change.accept(email, Instant.now(clock));
                            // Never about an email to the team itself: that would go round in circles.
                            if (email.getStatus() == NotificationStatus.FAILED && email.getAudience() != Audience.STAFF) {
                                staff.report(StaffProblem.EMAIL_GIVEN_UP);
                            }
                        }));
    }
}
