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
import tn.exploretunisia.payment.earnings.application.port.out.PartnerLedger;
import tn.exploretunisia.payment.earnings.application.port.out.PayoutAccounts;
import tn.exploretunisia.payment.earnings.domain.EarningsException;
import tn.exploretunisia.payment.earnings.domain.PartnerEntry;
import tn.exploretunisia.payment.earnings.domain.Payee;
import tn.exploretunisia.payment.earnings.domain.Referral;
import tn.exploretunisia.payment.earnings.domain.Sale;
import tn.exploretunisia.payment.payment.domain.Payment;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/** What the site owes the hotels out of its own commission (ADR-0031). Finance pays them by hand, like the providers. */
@Service
public class PartnerEarningsService {

    private static final ZoneId TUNISIA = ZoneId.of("Africa/Tunis");
    private static final String TYPE = Payee.Kind.PARTNER.label();

    /**
     * @param name          empty until identity-service has told it
     * @param accountDigits the end of the bank account; empty without one, and in the list
     */
    public record Account(UUID partnerId, String name, long balance, String currency, String accountDigits) {
    }

    private final PartnerLedger ledger;
    private final PayoutAccounts payoutAccounts;
    private final ProcessedEvents processed;
    private final CurrentPrincipal principal;
    private final AuditRecorder audit;
    private final Clock clock;

    PartnerEarningsService(PartnerLedger ledger, PayoutAccounts payoutAccounts, ProcessedEvents processed, CurrentPrincipal principal, AuditRecorder audit, Clock clock) {
        this.ledger = ledger;
        this.payoutAccounts = payoutAccounts;
        this.processed = processed;
        this.principal = principal;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * The outing took place, or the travelers did not come. Never for a cancelled booking. The caller has locked the
     * payment, so a repeated event adds nothing. booking-service has decided that the hotel counts.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void earned(Payment payment, Sale sale) {
        Referral referral = sale.referral();
        if (referral == null || ledger.knowsBooking(payment.getBookingId())) {
            return;
        }
        // Less than a millime stays with the site.
        long share = Math.multiplyExact(payment.getAmount(), payment.getPartnerPercent()) / 100;
        ledger.addShare(referral, payment.getBookingId(), YearMonth.from(sale.startAt().atZone(TUNISIA)), share, payment.getCurrency(),
                payment.getPartnerPercent(), Instant.now(clock));
    }

    @Transactional
    public void partnerChanged(UUID eventId, long version, UUID partner, String name) {
        if (processed.isNew(eventId)) {
            ledger.saveNameUnlessOlder(partner, name, version);
        }
    }

    /** One year after the account was closed. The amounts stay: they are the books of the site, and name nobody. */
    @Transactional
    public void partnerErased(UUID eventId, long version, UUID partner, String name) {
        if (processed.isNew(eventId)) {
            ledger.saveNameUnlessOlder(partner, name, version);
            payoutAccounts.erase(Payee.partner(partner));
        }
    }

    @Transactional(readOnly = true)
    public Account account(UUID partner) {
        return new Account(partner, ledger.nameOf(partner).orElse(null), ledger.balance(partner), Ledger.CURRENCY,
                payoutAccounts.summary(Payee.partner(partner)).map(PayoutAccounts.Summary::lastDigits).orElse(null));
    }

    /** For finance: a number nobody knows is an error, not an empty account. */
    @Transactional(readOnly = true)
    public Account knownAccount(UUID partner) {
        Account account = account(partner);
        if (account.name() == null && ledger.countEntries(partner) == 0) {
            throw new ResourceNotFoundException(TYPE, partner);
        }
        return account;
    }

    /** The bookings are counted first, so the balance never misses one of them. */
    @Transactional(readOnly = true)
    public EarningsService.Obligations obligations(UUID partner) {
        int settled = ledger.countBookings(partner);
        return new EarningsService.Obligations(ledger.balance(partner), settled);
    }

    @Transactional(readOnly = true)
    public PageResponse<PartnerEntry> entries(UUID partner, int page, int size) {
        return PageResponse.of(ledger.entries(partner, size, (long) page * size), page, size, ledger.countEntries(partner));
    }

    @Transactional(readOnly = true)
    public List<PartnerLedger.PartnerMonth> months(UUID partner, MonthRange range) {
        return ledger.months(partner, range);
    }

    @Transactional(readOnly = true)
    public PageResponse<Account> accounts(int page, int size) {
        return PageResponse.of(ledger.balances(size, (long) page * size).stream()
                .map(one -> new Account(one.partnerId(), one.name(), one.balance(), Ledger.CURRENCY, null)).toList(),
                page, size, ledger.countPartners());
    }

    /**
     * Finance has sent the money. The same key counts once, however often the button is pressed.
     *
     * @param accountVersion of the bank details that were opened; empty when it was paid another way
     */
    @Transactional
    public void payOut(UUID partner, long amount, String note, Long accountVersion, String key) {
        requireOthers(partner);
        ledger.lock(partner);
        PartnerEntry before = ledger.findPayout(partner, key).orElse(null);
        if (before != null) {
            if (before.amount() != -amount || !note.equals(before.note())) {
                throw EarningsException.keyReused();
            }
            return;
        }
        if (amount > ledger.balance(partner)) {
            throw EarningsException.aboveBalance();
        }
        String digits = null;
        if (accountVersion != null) {
            digits = payoutAccounts.summary(Payee.partner(partner)).filter(account -> account.version() == accountVersion)
                    .orElseThrow(EarningsException::accountChanged).lastDigits();
        }
        ledger.addPayout(partner, amount, note, digits, key, Instant.now(clock));
        audit.record("PAYOUT_RECORDED", TYPE, partner, amount + " " + Ledger.CURRENCY + ": " + note);
    }

    /** It was written down by mistake, or the transfer came back. */
    @Transactional
    public void reverse(UUID entry, String note) {
        PartnerEntry payout = ledger.findPayout(entry).orElseThrow(() -> new ResourceNotFoundException("Payout", entry));
        requireOthers(payout.partnerId());
        ledger.lock(payout.partnerId());
        if (ledger.findPayout(entry).orElseThrow().reversed()) {
            throw EarningsException.alreadyReversed();
        }
        ledger.reverse(payout, note, Instant.now(clock));
        audit.record("PAYOUT_REVERSED", TYPE, payout.partnerId(), -payout.amount() + " " + payout.currency() + ": " + note);
    }

    private void requireOthers(UUID partner) {
        if (principal.actsFor(partner)) {
            throw EarningsException.own();
        }
    }
}
