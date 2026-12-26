package tn.exploretunisia.review.review.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.review.review.domain.ReportTarget;

/** @param moderatorNotes for the staff only */
public record ReportDecisionRequest(@NotNull ReportTarget target, @NotNull Decision decision,
                                    @Size(max = 500) String moderatorNotes) {

    public enum Decision {
        KEEP,
        REMOVE
    }
}
