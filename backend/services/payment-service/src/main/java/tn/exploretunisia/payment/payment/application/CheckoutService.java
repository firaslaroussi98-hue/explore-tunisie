package tn.exploretunisia.payment.payment.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.payment.payment.application.port.out.PaymentAttemptRepository;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.Checkout;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.NewCheckout;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.RefusedException;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.UnavailableException;
import tn.exploretunisia.payment.payment.domain.Payment;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt.AttemptStatus;
import tn.exploretunisia.payment.payment.domain.PaymentDomainException;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Sends the traveler to the page of the payment company. */
@Service
public class CheckoutService {

    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);
    private static final int MOST_ATTEMPTS = 10;

    /** Either an open link that is used again, or a new attempt to start. */
    private record Step(String openLink, NewCheckout start) {
    }

    private final PaymentAttemptRepository attempts;
    private final AttemptService checks;
    private final Providers providers;
    private final PaymentLock locked;
    private final Clock clock;
    private final String site;

    CheckoutService(PaymentAttemptRepository attempts, AttemptService checks, Providers providers, PaymentLock locked,
                    Clock clock, @Value("${etx.payment.site-url}") String site) {
        this.attempts = attempts;
        this.checks = checks;
        this.providers = providers;
        this.locked = locked;
        this.clock = clock;
        this.site = site;
    }

    /** @return the address of the company's page */
    public String start(UUID paymentId, UUID customer, String language) {
        PaymentProvider provider = providers.require();
        // The open attempt may have failed or succeeded in the meantime.
        checks.travelerReturned(paymentId, customer);
        Step step = locked.payment(paymentId, payment -> next(payment, customer, language, provider.name()));
        if (step.openLink() != null) {
            return step.openLink();
        }
        UUID attemptId = step.start().attemptId();
        Checkout checkout;
        try {
            checkout = provider.start(step.start());
        } catch (RefusedException ex) {
            log.error("{} refused to start attempt {}: {}", provider.name(), attemptId, ex.getMessage());
            locked.changeAttempt(attemptId, (payment, attempt) ->
                    attempt.end(AttemptStatus.FAILED, "REFUSED_TO_START", Instant.now(clock)));
            throw new UnavailableException("The payment company refused to start");
        } catch (RuntimeException ex) {
            log.error("{} did not answer for attempt {}", provider.name(), attemptId, ex);
            locked.changeAttempt(attemptId, (payment, attempt) -> {
                if (attempt.isUnresolved()) {
                    attempt.unknown(PaymentAttempt.NO_ANSWER, ex.getMessage(), Instant.now(clock));
                }
            });
            throw new UnavailableException("The payment company does not answer");
        }
        locked.changeAttempt(attemptId, (payment, attempt) ->
                attempt.redirected(checkout.reference(), checkout.url(), Instant.now(clock)));
        return checkout.url();
    }

    private Step next(Payment payment, UUID customer, String language, String provider) {
        Instant now = Instant.now(clock);
        if (!payment.isOwnedBy(customer)) {
            throw new ResourceNotFoundException("Payment", payment.getId());
        }
        payment.requireOpen(now);
        List<PaymentAttempt> earlier = attempts.findByPaymentIdOrderByCreatedAtDesc(payment.getId());
        for (PaymentAttempt one : earlier) {
            if (one.getStatus() == AttemptStatus.REDIRECTED && one.getProvider().equals(provider)) {
                return new Step(one.getCheckoutUrl(), null);
            }
            boolean starting = one.getStatus() == AttemptStatus.CREATED && one.getNextCheckAt().isAfter(now);
            boolean maybePaid = one.getStatus() == AttemptStatus.UNKNOWN && one.getProviderReference() != null;
            if (starting || maybePaid) {
                throw PaymentDomainException.inProgress();
            }
        }
        if (earlier.size() >= MOST_ATTEMPTS) {
            throw PaymentDomainException.tooManyAttempts();
        }
        PaymentAttempt attempt = attempts.save(PaymentAttempt.create(payment.getId(), provider, payment.getExpiresAt(), now));
        return new Step(null, new NewCheckout(attempt.getId(), payment.getAmount(), payment.getCurrency(),
                site + "/" + language + "/bookings/" + payment.getBookingId() + "?payment=return", payment.getExpiresAt()));
    }
}
