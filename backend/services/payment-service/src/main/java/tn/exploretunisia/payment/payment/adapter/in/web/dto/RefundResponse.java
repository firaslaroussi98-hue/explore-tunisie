package tn.exploretunisia.payment.payment.adapter.in.web.dto;

import tn.exploretunisia.payment.payment.domain.Refund;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record RefundResponse(
        UUID id,
        UUID paymentId,
        BigDecimal amount,
        String currency,
        String status,
        String reason,
        Instant requestedAt,
        Instant completedAt
) {
    public static RefundResponse from(Refund refund) {
        return new RefundResponse(
                refund.getId(),
                refund.getPaymentId(),
                refund.getAmount(),
                refund.getCurrency(),
                refund.getStatus().name(),
                refund.getReason(),
                refund.getRequestedAt(),
                refund.getCompletedAt()
        );
    }
}
