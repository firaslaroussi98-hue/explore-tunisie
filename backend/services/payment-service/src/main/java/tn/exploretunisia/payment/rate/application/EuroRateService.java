package tn.exploretunisia.payment.rate.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.payment.rate.application.port.out.EuroRates;
import tn.exploretunisia.payment.rate.domain.EuroRate;
import tn.exploretunisia.payment.rate.domain.UnusualRateException;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

@Service
public class EuroRateService {

    private final EuroRates rates;
    private final AuditRecorder audit;
    private final CurrentPrincipal principal;
    private final Clock clock;

    EuroRateService(EuroRates rates, AuditRecorder audit, CurrentPrincipal principal, Clock clock) {
        this.rates = rates;
        this.audit = audit;
        this.principal = principal;
        this.clock = clock;
    }

    /** Empty when nobody entered one, or not for two weeks. */
    @Transactional(readOnly = true)
    public Optional<EuroRate> current() {
        return rates.latest().filter(rate -> rate.validUntil().isAfter(Instant.now(clock)));
    }

    @Transactional(readOnly = true)
    public PageResponse<EuroRate> list(int page, int size) {
        return PageResponse.of(rates.list(size, (long) page * size), page, size, rates.count());
    }

    /** @param confirmed the person looked again at a rate that is far from the last one */
    @Transactional
    public EuroRate enter(int millimesPerEuro, boolean confirmed) {
        rates.lock();
        Optional<EuroRate> previous = rates.latest();
        if (!confirmed && previous.filter(rate -> rate.isFarFrom(millimesPerEuro)).isPresent()) {
            throw new UnusualRateException(previous.get().millimesPerEuro());
        }
        Instant now = Instant.now(clock);
        rates.add(millimesPerEuro, principal.userId(), now);
        audit.record("EURO_RATE_CHANGED", "EuroRate", "EUR",
                previous.map(rate -> rate.millimesPerEuro() + " -> ").orElse("") + millimesPerEuro + " millimes");
        return new EuroRate(millimesPerEuro, now);
    }
}
