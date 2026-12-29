package tn.exploretunisia.payment.earnings.application;

import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.CorrelationIdFilter;
import tn.exploretunisia.payment.earnings.application.port.out.PayoutAccounts;
import tn.exploretunisia.payment.earnings.domain.BankAccount;
import tn.exploretunisia.payment.earnings.domain.EarningsException;
import tn.exploretunisia.payment.earnings.domain.Payee;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * The bank details of a provider or a hotel. A thief who changes them gets the next payout, so it needs a fresh login and
 * the owner is told by email. Only finance opens them, and every opening is in the audit log.
 */
@Service
public class PayoutAccountService {

    private static final Duration FRESH = Duration.ofMinutes(5);

    /** Without any digit. */
    record ProviderChanged(UUID providerId) {
    }

    /** @param userId who changed it: a hotel has one account, and nobody else needs to keep whose it is */
    record PartnerChanged(UUID partnerId, UUID userId) {
    }

    private final PayoutAccounts accounts;
    private final CurrentPrincipal principal;
    private final AuditRecorder audit;
    private final OutboxRecorder outbox;
    private final Clock clock;

    PayoutAccountService(PayoutAccounts accounts, CurrentPrincipal principal, AuditRecorder audit, OutboxRecorder outbox, Clock clock) {
        this.accounts = accounts;
        this.principal = principal;
        this.audit = audit;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Optional<PayoutAccounts.Summary> summary(Payee payee) {
        return accounts.summary(payee);
    }

    public boolean isFresh() {
        return principal.signedInAt().filter(login -> login.isAfter(Instant.now(clock).minus(FRESH))).isPresent();
    }

    @Transactional
    public PayoutAccounts.Summary change(Payee payee, String holder, String number) {
        if (!isFresh()) {
            throw EarningsException.loginAgain();
        }
        long version = accounts.save(payee, BankAccount.of(holder, number), Instant.now(clock));
        switch (payee.kind()) {
            case PROVIDER -> announce("payment.provider.v1", "provider.payout-account-changed.v1", payee, version, new ProviderChanged(payee.id()));
            case PARTNER -> announce("payment.partner.v1", "partner.payout-account-changed.v1", payee, version, new PartnerChanged(payee.id(), principal.userId()));
        }
        return accounts.summary(payee).orElseThrow();
    }

    private void announce(String topic, String type, Payee payee, long version, Object changed) {
        String id = payee.id().toString();
        outbox.record(topic, "PayoutAccount", id, EventEnvelope.of(type, 1, id, version, MDC.get(CorrelationIdFilter.MDC_KEY), changed));
    }

    @Transactional
    public PayoutAccounts.Opened open(Payee payee) {
        if (principal.actsFor(payee.id())) {
            throw EarningsException.own();
        }
        PayoutAccounts.Opened opened = accounts.open(payee).orElseThrow(() -> new ResourceNotFoundException("Payout account", payee.id()));
        audit.record("PAYOUT_ACCOUNT_OPENED", payee.kind().label(), payee.id(), null);
        return opened;
    }
}
