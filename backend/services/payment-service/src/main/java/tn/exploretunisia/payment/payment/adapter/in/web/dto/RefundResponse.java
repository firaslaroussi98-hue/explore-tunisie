package tn.exploretunisia.payment.payment.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import tn.exploretunisia.payment.payment.domain.Payment;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt;
import tn.exploretunisia.payment.payment.domain.Refund;

import java.time.Instant;
import java.util.UUID;

/** For finance. It says nothing about who paid. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RefundResponse(UUID id, UUID bookingId, String provider, String providerReference, long amount,
                             @Schema(description = "What was paid. More than amount for a part.") long paidAmount, String currency,
                             Refund.RefundStatus status, Refund.Reason reason,
                             @Schema(description = "The payment company cannot return a part: send it another way") boolean byHand, Instant requestedAt, Instant completedAt) {

    public static RefundResponse of(Refund refund, Payment payment, PaymentAttempt attempt) {
        return new RefundResponse(refund.getId(), payment.getBookingId(), attempt.getProvider(), attempt.getProviderReference(),
                refund.getAmount(), payment.getAmount(), refund.getCurrency(), refund.getStatus(), refund.getReason(), refund.isByHand(), refund.getRequestedAt(),
                refund.getCompletedAt());
    }
}
