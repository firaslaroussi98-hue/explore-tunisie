package tn.exploretunisia.catalog.activity.application.event;

/** Event type names double as Kafka topic names for catalog-owned events. */
public final class ActivityEventTypes {

    public static final String ACTIVITY_PUBLISHED = "activity.published.v1";
    public static final String ACTIVITY_SUSPENDED = "activity.suspended.v1";

    private ActivityEventTypes() {
    }
}
