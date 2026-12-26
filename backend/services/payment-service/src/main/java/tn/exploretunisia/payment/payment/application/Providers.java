package tn.exploretunisia.payment.payment.application;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.UnavailableException;

import java.util.Optional;

/** The one payment company that is set up. None is a valid state: then nothing can be paid, and the site says so. */
@Component
public class Providers {

    private final ObjectProvider<PaymentProvider> providers;

    Providers(ObjectProvider<PaymentProvider> providers) {
        this.providers = providers;
    }

    public boolean available() {
        return current().isPresent();
    }

    Optional<PaymentProvider> current() {
        return Optional.ofNullable(providers.getIfAvailable());
    }

    PaymentProvider require() {
        return current().orElseThrow(() -> new UnavailableException("No payment company is set up"));
    }
}
