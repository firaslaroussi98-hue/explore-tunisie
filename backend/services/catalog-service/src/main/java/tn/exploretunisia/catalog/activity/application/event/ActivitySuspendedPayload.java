package tn.exploretunisia.catalog.activity.application.event;

import java.util.UUID;

/** Payload of {@code activity.suspended.v1}. */
public record ActivitySuspendedPayload(
        UUID activityId,
        UUID providerId,
        String title
) {
}
