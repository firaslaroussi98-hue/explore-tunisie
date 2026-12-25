package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.booking.booking.domain.Booking;
import tn.exploretunisia.booking.booking.domain.BookingStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record BookingResponse(
        UUID id,
        UUID scheduleId,
        UUID activityId,
        UUID providerId,
        UUID customerId,
        String activityTitle,
        BookingStatus status,
        int participantsCount,
        BigDecimal unitPriceAmount,
        String unitPriceCurrency,
        BigDecimal totalAmount,
        String totalCurrency,
        Instant holdExpiresAt,
        Instant createdAt,
        List<ParticipantResponse> participants,
        List<BookingStatusHistoryResponse> statusHistory
) {

    public static BookingResponse of(Booking b, List<ParticipantResponse> participants,
                                     List<BookingStatusHistoryResponse> statusHistory) {
        return new BookingResponse(b.getId(), b.getScheduleId(), b.getActivityId(), b.getProviderId(),
                b.getCustomerId(), b.getActivityTitle(), b.getStatus(), b.getParticipantsCount(),
                b.getUnitPriceAmount(), b.getUnitPriceCurrency(), b.getTotalAmount(), b.getTotalCurrency(),
                b.getHoldExpiresAt(), b.getCreatedAt(), participants, statusHistory);
    }
}
