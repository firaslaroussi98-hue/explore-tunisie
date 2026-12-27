package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.exploretunisia.booking.booking.domain.CancellationTerms;

import java.util.List;

/** One line of a cancellation rule. The sites write it in words, so that they cannot say another rule. */
public record CancellationStep(
        @Schema(description = "Until this many hours before the start") long hours,
        @Schema(description = "How much of the price comes back, in percent") int percent
) {

    public static List<CancellationStep> of(CancellationTerms terms) {
        return terms.steps().stream().map(step -> new CancellationStep(step.before().toHours(), step.percent())).toList();
    }
}
