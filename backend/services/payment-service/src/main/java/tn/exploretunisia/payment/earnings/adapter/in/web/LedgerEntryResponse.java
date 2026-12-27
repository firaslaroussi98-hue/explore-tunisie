package tn.exploretunisia.payment.earnings.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.payment.earnings.domain.LedgerEntry;

import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LedgerEntryResponse(UUID id, LedgerEntry.Type type, long amount, String currency, UUID bookingId, UUID scheduleId,
                                  Instant activityAt, Integer percent, String note, String accountDigits, Instant occurredAt, boolean reversed) {

    static PageResponse<LedgerEntryResponse> of(PageResponse<LedgerEntry> page) {
        return PageResponse.of(page.items().stream().map(one -> new LedgerEntryResponse(one.id(), one.type(), one.amount(), one.currency(),
                one.bookingId(), one.scheduleId(), one.activityAt(), one.percent(), one.note(), one.accountDigits(), one.occurredAt(), one.reversed())).toList(),
                page.page(), page.size(), page.totalElements());
    }
}
