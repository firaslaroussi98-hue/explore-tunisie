package tn.exploretunisia.payment.payment.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.payment.payment.application.port.out.DomainEventPublisher;
import tn.exploretunisia.payment.payment.application.port.out.PaymentAttemptRepository;
import tn.exploretunisia.payment.payment.application.port.out.PaymentGateway;
import tn.exploretunisia.payment.payment.application.port.out.PaymentGateway.VerifiedWebhookEvent;
import tn.exploretunisia.payment.payment.application.port.out.PaymentGateway.WebhookEventType;
import tn.exploretunisia.payment.payment.application.port.out.PaymentRepository;
import tn.exploretunisia.payment.payment.application.port.out.PaymentWebhookEventRepository;
import tn.exploretunisia.payment.payment.application.port.out.RefundRepository;
import tn.exploretunisia.payment.payment.domain.Payment;
import tn.exploretunisia.payment.payment.domain.PaymentDomainException;
import tn.exploretunisia.payment.payment.domain.Refund;
import tn.exploretunisia.payment.payment.domain.Refund.RefundStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-20T10:00:00Z");

    @Mock
    private PaymentRepository payments;
    @Mock
    private PaymentAttemptRepository attempts;
    @Mock
    private RefundRepository refunds;
    @Mock
    private PaymentWebhookEventRepository webhooks;
    @Mock
    private DomainEventPublisher outbox;
    @Mock
    private AuditRecorder audit;
    @Mock
    private PlatformTransactionManager transactions;
    @Mock
    private PaymentGateway gateway;

    private PaymentService service;
    private Payment payment;

    @BeforeEach
    void setUp() {
        service = new PaymentService(payments, attempts, refunds, webhooks, outbox, audit,
                Clock.fixed(NOW, ZoneOffset.UTC), transactions);
        payment = Payment.createForBooking(UUID.randomUUID(), UUID.randomUUID(), 120_000L, "TND", "sandbox",
                "booking:1", NOW.plusSeconds(900), NOW);
        payment.attachCheckout("sandbox", "sbx_1", "https://pay.test", null, NOW);
        lenient().when(payments.findById(payment.getId())).thenReturn(Optional.of(payment));
        lenient().when(payments.lockByProviderAndProviderReference("sandbox", "sbx_1"))
                .thenReturn(Optional.of(payment));
    }

    @Test
    void aSecondSuccessNotificationWithANewIdIsNotPublishedAgain() {
        when(gateway.verifyWebhook(any(), any())).thenReturn(succeeded("event-1"), succeeded("event-2"));

        service.handleWebhook("sandbox", gateway, "{}", Map.of());
        service.handleWebhook("sandbox", gateway, "{}", Map.of());

        verify(outbox, times(1)).publish(any(), any(), any());
        verify(webhooks, times(2)).save(any());
    }

    @Test
    void aRefundAlreadyBeingProcessedIsNeverSentTwice() {
        Refund refund = storedRefund();
        refund.startProcessing(NOW);

        assertThatThrownBy(() -> service.processRefund(refund.getId(), gateway))
                .isInstanceOf(PaymentDomainException.class);
        verify(gateway, never()).refund(any());
    }

    @Test
    void aRefundWithAnUnknownOutcomeIsNotDeclaredFailed() {
        Refund refund = storedRefund();
        when(gateway.refund(any())).thenThrow(new IllegalStateException("read timed out"));

        assertThatThrownBy(() -> service.processRefund(refund.getId(), gateway)).hasMessage("read timed out");

        assertThat(refund.getStatus()).isEqualTo(RefundStatus.PROCESSING);
        ArgumentCaptor<EventEnvelope<?>> event = ArgumentCaptor.captor();
        verify(outbox).publish(any(), any(), event.capture());
        assertThat(event.getValue().eventType()).isEqualTo("payment.reconciliation.required.v1");
    }

    @Test
    void aRefundRefusedByTheProviderFails() {
        Refund refund = storedRefund();
        when(gateway.refund(any())).thenReturn(new PaymentGateway.RefundOutcome(null, false, "refused"));

        assertThat(service.processRefund(refund.getId(), gateway).getStatus()).isEqualTo(RefundStatus.FAILED);
        verify(audit).record("REFUND_SENT", "Refund", refund.getId(), null);
    }

    private Refund storedRefund() {
        payment.markSucceeded("sbx_1", NOW);
        Refund refund = Refund.request(payment.getId(), 120_000L, "TND", "cancelled", "system", "refund:1", NOW);
        when(refunds.findById(refund.getId())).thenReturn(Optional.of(refund));
        return refund;
    }

    private static VerifiedWebhookEvent succeeded(String eventId) {
        return new VerifiedWebhookEvent(eventId, WebhookEventType.PAYMENT_SUCCEEDED, "sbx_1", 120_000L, "TND",
                null, NOW);
    }
}
