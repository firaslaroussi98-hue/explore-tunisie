package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.activity.domain.ActivityStatusHistory;

import java.time.Instant;

public record ActivityStatusHistoryResponse(
        ActivityStatus fromStatus,
        ActivityStatus toStatus,
        String changedBy,
        String reason,
        Instant changedAt
) {

    public static ActivityStatusHistoryResponse from(ActivityStatusHistory h) {
        return new ActivityStatusHistoryResponse(
                h.getFromStatus(), h.getToStatus(), h.getChangedBy(), h.getReason(), h.getChangedAt());
    }
}
