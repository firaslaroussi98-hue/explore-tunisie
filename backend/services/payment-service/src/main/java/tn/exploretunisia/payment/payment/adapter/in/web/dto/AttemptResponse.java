package tn.exploretunisia.payment.payment.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.payment.payment.domain.Payment;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt;

import java.time.Instant;
import java.util.UUID;

/** For finance: a payment whose result is not clear. It says nothing about who paid. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AttemptResponse(UUID id, UUID bookingId, long amount, String currency, String provider, String providerReference,
                              String problem, Instant createdAt, Instant lastCheckedAt) {

    public static AttemptResponse of(PaymentAttempt attempt, Payment payment) {
        return new AttemptResponse(attempt.getId(), payment.getBookingId(), payment.getAmount(), payment.getCurrency(),
                attempt.getProvider(), attempt.getProviderReference(), attempt.getErrorCode(), attempt.getCreatedAt(),
                attempt.getLastCheckedAt());
    }
}
