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

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * The bank details of a provider. A thief who changes them gets the next payout, so it needs a fresh login and the
 * provider is told by email. Only finance opens them, and every opening is in the audit log.
 */
@Service
public class PayoutAccountService {

    static final String TOPIC = "payment.provider.v1";
    static final String CHANGED = "provider.payout-account-changed.v1";
    private static final Duration FRESH = Duration.ofMinutes(5);

    /** Without any digit. */
    record Changed(UUID providerId) {
    }

    public record Opened(BankAccount account, PayoutAccounts.Summary summary) {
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
    public Optional<PayoutAccounts.Summary> summary(UUID provider) {
        return accounts.summary(provider);
    }

    public boolean isFresh() {
        return principal.signedInAt().filter(login -> login.isAfter(Instant.now(clock).minus(FRESH))).isPresent();
    }

    @Transactional
    public PayoutAccounts.Summary change(UUID provider, String holder, String number) {
        if (!isFresh()) {
            throw EarningsException.loginAgain();
        }
        long version = accounts.save(provider, BankAccount.of(holder, number), Instant.now(clock));
        String id = provider.toString();
        outbox.record(TOPIC, "PayoutAccount", id, EventEnvelope.of(CHANGED, 1, id, version, MDC.get(CorrelationIdFilter.MDC_KEY),
                new Changed(provider)));
        return accounts.summary(provider).orElseThrow();
    }

    @Transactional
    public Opened open(UUID provider) {
        if (principal.actsFor(provider)) {
            throw EarningsException.own();
        }
        BankAccount account = accounts.open(provider).orElseThrow(() -> new ResourceNotFoundException("Payout account", provider));
        audit.record("PAYOUT_ACCOUNT_OPENED", "Provider", provider, null);
        return new Opened(account, accounts.summary(provider).orElseThrow());
    }
}
