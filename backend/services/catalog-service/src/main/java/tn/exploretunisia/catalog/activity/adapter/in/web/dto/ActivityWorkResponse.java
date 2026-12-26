package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.catalog.activity.domain.ActivityAction;
import tn.exploretunisia.catalog.activity.domain.ActivityContent;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.activity.domain.RevisionStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * An activity as its provider and the staff see it.
 *
 * @param version sent back with a change or a decision
 * @param live    what travelers see, or saw before a suspension; missing before the first approval
 * @param open    the version being written or reviewed; missing when nothing is changing
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActivityWorkResponse(UUID id, UUID providerId, String providerName, ActivityStatus status, long version,
                                   Instant publishedAt, ActivityContent live, Open open, List<PhotoResponse> photos,
                                   List<Event> history) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Open(RevisionStatus status, ActivityContent content, String decisionReason, Instant submittedAt) {
    }

    /** Without the name of the staff member, which is in the audit log. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Event(ActivityAction action, String reason, Instant at) {
    }
}
