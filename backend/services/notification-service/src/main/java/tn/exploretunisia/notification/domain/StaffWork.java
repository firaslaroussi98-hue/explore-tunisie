package tn.exploretunisia.notification.domain;

import java.util.Arrays;

/** Work of the team, in the order of the email. */
public enum StaffWork {
    PROVIDER_APPLICATIONS("provider-applications", "MODERATOR"),
    PROVIDER_NAMES("provider-names", "MODERATOR"),
    PARTNERS("partners", "MODERATOR"),
    ACTIVITIES("activities", "MODERATOR"),
    REVIEWS("reviews", "MODERATOR"),
    REVIEW_REPORTS("review-reports", "MODERATOR"),
    DATES_IN_DOUBT("dates-in-doubt", "SUPPORT"),
    REFUNDS("refunds", "FINANCE"),
    PAYMENTS("payments", "FINANCE"),
    EURO_RATE("euro-rate", "FINANCE"),
    FAILED_EVENTS("failed-events", "ADMIN"),
    FAILED_EMAILS("failed-emails", "ADMIN");

    private final String announced;
    private final String role;

    StaffWork(String announced, String role) {
        this.announced = announced;
        this.role = role;
    }

    /** @param announced how the services call it */
    public static StaffWork of(String announced) {
        return Arrays.stream(values()).filter(work -> work.announced.equals(announced)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown work " + announced));
    }

    public String role() {
        return role;
    }
}
