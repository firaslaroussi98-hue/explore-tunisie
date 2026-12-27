package tn.exploretunisia.notification.domain;

import java.time.Duration;

/** What the team is told by email, and which part of it. If nobody has that role, the administrators are told. */
public enum StaffProblem {
    EVENT_GIVEN_UP("ADMIN", NotificationType.STAFF_EVENT_GIVEN_UP, Duration.ofHours(1)),
    EMAIL_GIVEN_UP("ADMIN", NotificationType.STAFF_EMAIL_GIVEN_UP, Duration.ofHours(1)),
    REFUND_TO_HANDLE("FINANCE", NotificationType.STAFF_REFUND_TO_HANDLE, Duration.ofHours(1)),
    PAYMENT_TO_CHECK("FINANCE", NotificationType.STAFF_PAYMENT_TO_CHECK, Duration.ofHours(1)),
    DISK_NEARLY_FULL("ADMIN", NotificationType.STAFF_DISK_NEARLY_FULL, Duration.ofDays(1));

    private final String role;
    private final NotificationType message;
    private final Duration atMostEvery;

    StaffProblem(String role, NotificationType message, Duration atMostEvery) {
        this.role = role;
        this.message = message;
        this.atMostEvery = atMostEvery;
    }

    public String role() {
        return role;
    }

    public NotificationType message() {
        return message;
    }

    /** The first one is told at once, the next ones together after this time. */
    public Duration atMostEvery() {
        return atMostEvery;
    }
}
