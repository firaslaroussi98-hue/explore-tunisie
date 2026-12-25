package tn.exploretunisia.payment.payment.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentTest {

    private static final Instant NOW = Instant.parse("2026-10-20T10:00:00Z");

    private Payment pendingPayment() {
        return Payment.createForBooking(UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("120.00"), "TND", "none", "booking:1",
                NOW.plusSeconds(1800), NOW);
    }

    @Test
    void onlyPendingPaymentCanSucceed() {
        Payment payment = pendingPayment();
        payment.markSucceeded("sbx_1", NOW.plusSeconds(60));

        assertThat(payment.getStatus()).isEqualTo(Payment.PaymentStatus.SUCCEEDED);
        assertThat(payment.getProviderReference()).isEqualTo("sbx_1");

        // Idempotent replay is a no-op.
        payment.markSucceeded("sbx_1", NOW.plusSeconds(61));
        assertThat(payment.getStatus()).isEqualTo(Payment.PaymentStatus.SUCCEEDED);
    }

    @Test
    void failedPaymentCannotBecomeSuccessful() {
        Payment payment = pendingPayment();
        payment.markFailed(NOW.plusSeconds(60));

        assertThatThrownBy(() -> payment.markSucceeded("sbx_1", NOW.plusSeconds(61)))
                .isInstanceOf(PaymentDomainException.class)
                .hasMessageContaining("FAILED");
    }

    @Test
    void expiredPaymentCannotBeCharged() {
        Payment payment = pendingPayment();
        payment.markExpired(NOW.plusSeconds(1801));

        assertThatThrownBy(() -> payment.markSucceeded("sbx_1", NOW.plusSeconds(1802)))
                .isInstanceOf(PaymentDomainException.class)
                .hasMessageContaining("EXPIRED");
    }

    @Test
    void zeroAmountIsRejected() {
        assertThatThrownBy(() -> Payment.createForBooking(UUID.randomUUID(), UUID.randomUUID(),
                BigDecimal.ZERO, "TND", "none", "booking:2", NOW, NOW))
                .isInstanceOf(PaymentDomainException.class)
                .hasMessageContaining("positive");
    }

    @Test
    void refundCannotCompleteAfterFailure() {
        Refund refund = Refund.request(UUID.randomUUID(), new BigDecimal("50.00"), "TND",
                "customer cancelled", "system", "refund:1", NOW);
        refund.startProcessing(NOW);
        refund.fail(NOW);

        assertThatThrownBy(() -> refund.complete("sbxrf_1", NOW))
                .isInstanceOf(PaymentDomainException.class)
                .hasMessageContaining("FAILED");
    }

    @Test
    void refundCanCompleteAfterProcessing() {
        Refund refund = Refund.request(UUID.randomUUID(), new BigDecimal("50.00"), "TND",
                "customer cancelled", "system", "refund:2", NOW);
        refund.startProcessing(NOW);
        refund.complete("sbxrf_1", NOW.plusSeconds(10));

        assertThat(refund.getStatus()).isEqualTo(Refund.RefundStatus.COMPLETED);
        assertThat(refund.getProviderRefundId()).isEqualTo("sbxrf_1");
        assertThat(refund.getCompletedAt()).isEqualTo(NOW.plusSeconds(10));
    }
}
