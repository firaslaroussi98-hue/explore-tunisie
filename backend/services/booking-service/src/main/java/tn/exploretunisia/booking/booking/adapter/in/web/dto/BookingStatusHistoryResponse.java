package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import tn.exploretunisia.booking.booking.domain.BookingStatus;
import tn.exploretunisia.booking.booking.domain.BookingStatusHistory;

import java.time.Instant;

public record BookingStatusHistoryResponse(
        BookingStatus fromStatus,
        BookingStatus toStatus,
        String changedBy,
        String reason,
        Instant changedAt
) {

    public static BookingStatusHistoryResponse from(BookingStatusHistory h) {
        return new BookingStatusHistoryResponse(h.getFromStatus(), h.getToStatus(), h.getChangedBy(),
                h.getReason(), h.getChangedAt());
    }
}
