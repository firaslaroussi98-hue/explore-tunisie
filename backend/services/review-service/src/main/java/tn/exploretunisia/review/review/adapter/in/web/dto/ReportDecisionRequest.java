package tn.exploretunisia.review.review.adapter.in.web.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.review.review.domain.ReportTarget;

import java.util.List;
import java.util.UUID;

/**
 * @param reportIds      the reports that the moderator read; one that arrived later keeps waiting
 * @param moderatorNotes for the staff only
 */
public record ReportDecisionRequest(@NotNull ReportTarget target, @NotNull Decision decision,
                                    @NotEmpty List<@NotNull UUID> reportIds,
                                    @Size(max = 500) String moderatorNotes) {

    public enum Decision {
        KEEP,
        REMOVE
    }
}
