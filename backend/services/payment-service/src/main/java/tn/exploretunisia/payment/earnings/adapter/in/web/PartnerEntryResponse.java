package tn.exploretunisia.payment.earnings.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.payment.earnings.domain.PartnerEntry;

import java.time.Instant;
import java.util.UUID;
import java.util.function.Function;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PartnerEntryResponse(UUID id, PartnerEntry.Type type, long amount, String currency,
                                   @Schema(description = "Only for finance") UUID bookingId, UUID activityId, String activityTitle,
                                   @Schema(description = "Of the outing, such as 2027-05") String month, Integer percent, String note, String accountDigits,
                                   @Schema(description = "For the hotel only of a payout") Instant occurredAt, boolean reversed) {

    static PageResponse<PartnerEntryResponse> forFinance(PageResponse<PartnerEntry> page) {
        return of(page, one -> from(one, one.bookingId(), one.occurredAt()));
    }

    /** Travelers were told that the hotel sees the activity, the month and its share, and never the date. */
    static PageResponse<PartnerEntryResponse> forHotel(PageResponse<PartnerEntry> page) {
        return of(page, one -> from(one, null, one.type() == PartnerEntry.Type.SHARE ? null : one.occurredAt()));
    }

    private static PageResponse<PartnerEntryResponse> of(PageResponse<PartnerEntry> page, Function<PartnerEntry, PartnerEntryResponse> response) {
        return PageResponse.of(page.items().stream().map(response).toList(), page.page(), page.size(), page.totalElements());
    }

    private static PartnerEntryResponse from(PartnerEntry one, UUID bookingId, Instant occurredAt) {
        return new PartnerEntryResponse(one.id(), one.type(), one.amount(), one.currency(), bookingId, one.activityId(), one.activityTitle(),
                one.month(), one.percent(), one.note(), one.accountDigits(), occurredAt, one.reversed());
    }
}
