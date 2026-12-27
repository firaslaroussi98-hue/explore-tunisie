package tn.exploretunisia.payment.earnings.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.event.ProcessedEvents;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.MonthRange;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.payment.earnings.application.port.out.Ledger;
import tn.exploretunisia.payment.earnings.domain.EarningsException;
import tn.exploretunisia.payment.earnings.domain.LedgerEntry;
import tn.exploretunisia.payment.earnings.domain.LedgerEntry.Type;
import tn.exploretunisia.payment.earnings.domain.Sale;
import tn.exploretunisia.payment.payment.domain.Payment;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** What the site owes its providers. Finance sends the money by hand and writes it down here. */
@Service
public class EarningsService {

    /** @param businessName empty until identity-service has told it */
    public record Account(UUID providerId, String businessName, long balance, String currency) {
    }

    private final Ledger ledger;
    private final ProcessedEvents processed;
    private final CurrentPrincipal principal;
    private final AuditRecorder audit;
    private final Clock clock;

    EarningsService(Ledger ledger, ProcessedEvents processed, CurrentPrincipal principal, AuditRecorder audit, Clock clock) {
        this.ledger = ledger;
        this.processed = processed;
        this.principal = principal;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * A booking is over: what was not given back is shared. The caller has locked the payment, so a repeated event adds
     * nothing. After a full refund nobody earned anything, and nothing is written.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void earned(Payment payment, Sale sale, long refund) {
        long kept = payment.getAmount() - refund;
        if (kept == 0 || ledger.knowsBooking(payment.getBookingId())) {
            return;
        }
        Instant now = Instant.now(clock);
        UUID booking = payment.getBookingId();
        ledger.add(Type.GROSS, payment.getAmount(), payment.getCurrency(), booking, sale, null, now);
        if (refund > 0) {
            ledger.add(Type.REFUND, -refund, payment.getCurrency(), booking, sale, null, now);
        }
        // Less than a millime stays with the provider.
        long commission = Math.multiplyExact(kept, payment.getCommissionPercent()) / 100;
        if (commission > 0) {
            ledger.add(Type.COMMISSION, -commission, payment.getCurrency(), booking, sale, payment.getCommissionPercent(), now);
        }
    }

    @Transactional
    public void providerChanged(UUID eventId, long version, UUID provider, String businessName) {
        if (processed.isNew(eventId)) {
            ledger.saveNameUnlessOlder(provider, businessName, version);
        }
    }

    @Transactional(readOnly = true)
    public Account account(UUID provider) {
        return new Account(provider, ledger.nameOf(provider).orElse(null), ledger.balance(provider), Ledger.CURRENCY);
    }

    /** For finance: a number nobody knows is an error, not an empty account. */
    @Transactional(readOnly = true)
    public Account knownAccount(UUID provider) {
        Account account = account(provider);
        if (account.businessName() == null && ledger.countEntries(provider) == 0) {
            throw new ResourceNotFoundException("Provider", provider);
        }
        return account;
    }

    @Transactional(readOnly = true)
    public PageResponse<LedgerEntry> entries(UUID provider, int page, int size) {
        return PageResponse.of(ledger.entries(provider, size, (long) page * size), page, size, ledger.countEntries(provider));
    }

    @Transactional(readOnly = true)
    public List<Ledger.Month> months(UUID provider, MonthRange range) {
        return ledger.months(provider, range);
    }

    @Transactional(readOnly = true)
    public PageResponse<Account> accounts(int page, int size) {
        return PageResponse.of(ledger.balances(size, (long) page * size).stream()
                .map(one -> new Account(one.providerId(), one.businessName(), one.balance(), Ledger.CURRENCY)).toList(),
                page, size, ledger.countProviders());
    }

    /** Finance has sent the money. The same key counts once, however often the button is pressed. */
    @Transactional
    public void payOut(UUID provider, long amount, String note, String key) {
        requireOthers(provider);
        ledger.lock(provider);
        LedgerEntry before = ledger.findPayout(provider, key).orElse(null);
        if (before != null) {
            if (before.amount() != -amount || !note.equals(before.note())) {
                throw EarningsException.keyReused();
            }
            return;
        }
        if (amount > ledger.balance(provider)) {
            throw EarningsException.aboveBalance();
        }
        ledger.addPayout(provider, amount, note, key, Instant.now(clock));
        audit.record("PAYOUT_RECORDED", "Provider", provider, amount + " " + Ledger.CURRENCY + ": " + note);
    }

    /** It was written down by mistake, or the transfer came back. */
    @Transactional
    public void reverse(UUID entry, String note) {
        LedgerEntry payout = ledger.findPayout(entry).orElseThrow(() -> new ResourceNotFoundException("Payout", entry));
        requireOthers(payout.providerId());
        ledger.lock(payout.providerId());
        if (ledger.findPayout(entry).orElseThrow().reversed()) {
            throw EarningsException.alreadyReversed();
        }
        ledger.reverse(payout, note, Instant.now(clock));
        audit.record("PAYOUT_REVERSED", "Provider", payout.providerId(), -payout.amount() + " " + payout.currency() + ": " + note);
    }

    private void requireOthers(UUID provider) {
        if (principal.actsFor(provider)) {
            throw EarningsException.own();
        }
    }
}
