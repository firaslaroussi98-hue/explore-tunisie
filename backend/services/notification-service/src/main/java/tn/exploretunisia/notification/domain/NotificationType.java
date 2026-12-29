package tn.exploretunisia.notification.domain;

import static tn.exploretunisia.notification.domain.Audience.PROVIDER;
import static tn.exploretunisia.notification.domain.Audience.STAFF;
import static tn.exploretunisia.notification.domain.Audience.TRAVELER;

/** What a message is about. Every type with an email needs its texts in {@code messages/email_*.properties}. */
public enum NotificationType {
    BOOKING_CONFIRMED(TRAVELER, true),
    /** The confirmation says it by email. */
    PAYMENT_SUCCEEDED(TRAVELER, false),
    /** The traveler is on the page and sees it. */
    PAYMENT_FAILED(TRAVELER, false),
    BOOKING_CANCELLED(TRAVELER, true),
    REFUND_COMPLETED(TRAVELER, true),
    BOOKING_REMINDER(TRAVELER, true),
    /** After the outing, once: how was it? */
    REVIEW_REMINDER(TRAVELER, true),
    /** By email only: nobody can sign in to read it. */
    ACCOUNT_CLOSED(TRAVELER, true),
    /** The activity or its provider was suspended: support decides whether the date takes place. */
    BOOKING_IN_DOUBT(TRAVELER, true),
    BOOKING_BACK_ON(TRAVELER, true),

    PROVIDER_BOOKING_CONFIRMED(PROVIDER, true),
    PROVIDER_BOOKING_CANCELLED(PROVIDER, true),
    PROVIDER_APPROVED(PROVIDER, true),
    PROVIDER_REJECTED(PROVIDER, true),
    PROVIDER_CHANGES_REQUESTED(PROVIDER, true),
    PROVIDER_SUSPENDED(PROVIDER, true),
    PROVIDER_REACTIVATED(PROVIDER, true),
    PROVIDER_NAME_ACCEPTED(PROVIDER, true),
    PROVIDER_NAME_REFUSED(PROVIDER, true),
    /** The documents of an application that was never sent are deleted soon. */
    PROVIDER_DOCUMENTS_REMINDER(PROVIDER, true),
    /** The licence for trips with nights. */
    PROVIDER_STAYS_APPROVED(PROVIDER, true),
    PROVIDER_STAYS_REJECTED(PROVIDER, true),
    PROVIDER_STAYS_CHANGES_REQUESTED(PROVIDER, true),
    PROVIDER_STAYS_WITHDRAWN(PROVIDER, true),
    PROVIDER_STAYS_REMINDER(PROVIDER, true),
    /** If it was not them, a thief would get the next payout. */
    PROVIDER_BANK_DETAILS_CHANGED(PROVIDER, true),
    /** A hotel works in the same space as a provider, so its messages are found there. */
    PARTNER_ACCEPTED(PROVIDER, true),
    PARTNER_REFUSED(PROVIDER, true),
    PARTNER_SUSPENDED(PROVIDER, true),
    PARTNER_REACTIVATED(PROVIDER, true),
    PARTNER_BANK_DETAILS_CHANGED(PROVIDER, true),
    ACTIVITY_APPROVED(PROVIDER, true),
    ACTIVITY_REJECTED(PROVIDER, true),
    ACTIVITY_SUSPENDED(PROVIDER, true),
    ACTIVITY_REINSTATED(PROVIDER, true),
    /** On the site only: it can wait until they open their space. */
    PROVIDER_REVIEW_PUBLISHED(PROVIDER, false),

    STAFF_EVENT_GIVEN_UP(STAFF, true),
    STAFF_EMAIL_GIVEN_UP(STAFF, true),
    STAFF_REFUND_TO_HANDLE(STAFF, true),
    STAFF_PAYMENT_TO_CHECK(STAFF, true),
    STAFF_DISK_NEARLY_FULL(STAFF, true),
    /** Once a day. */
    STAFF_WORK_WAITING(STAFF, true);

    private final Audience audience;
    private final boolean emailed;

    NotificationType(Audience audience, boolean emailed) {
        this.audience = audience;
        this.emailed = emailed;
    }

    public Audience audience() {
        return audience;
    }

    public boolean isEmailed() {
        return emailed;
    }
}
