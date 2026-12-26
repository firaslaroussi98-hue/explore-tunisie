package tn.exploretunisia.payment.payment.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.payment.payment.application.PaymentService;
import tn.exploretunisia.payment.payment.domain.Payment;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt.AttemptStatus;
import tn.exploretunisia.payment.payment.domain.Refund;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * What the traveler sees.
 *
 * @param available   false when no payment company is set up: then nothing can be paid
 * @param lastAttempt how the newest attempt stands; empty before the first one
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PaymentResponse(UUID id, UUID bookingId, long amount, String currency, Payment.PaymentStatus status,
                              boolean available, Instant expiresAt, AttemptStatus lastAttempt, List<Returned> refunds) {

    /** @param completedAt empty while the money is on its way back */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Returned(long amount, String currency, Refund.Reason reason, Instant requestedAt, Instant completedAt) {
    }

    public static PaymentResponse of(PaymentService.View view, boolean available) {
        Payment payment = view.payment();
        return new PaymentResponse(payment.getId(), payment.getBookingId(), payment.getAmount(), payment.getCurrency(),
                payment.getStatus(), available, payment.getExpiresAt(),
                view.attempts().stream().findFirst().map(PaymentAttempt::getStatus).orElse(null),
                view.refunds().stream().map(one -> new Returned(one.getAmount(), one.getCurrency(), one.getReason(),
                        one.getRequestedAt(), one.getCompletedAt())).toList());
    }
}
