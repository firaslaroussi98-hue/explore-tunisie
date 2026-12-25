package tn.exploretunisia.payment.payment.adapter.in.web;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import tn.exploretunisia.payment.payment.application.port.out.PaymentGateway;
import tn.exploretunisia.payment.payment.application.port.out.PaymentGatewayUnavailableException;
import tn.exploretunisia.payment.shared.error.ResourceNotFoundException;

/**
 * Resolves the single configured provider adapter. No adapter is a valid state: checkout and
 * refunds then fail with 503 instead of pretending to be a real payment provider.
 */
@Component
public class PaymentGatewayResolver {

    private final ObjectProvider<PaymentGateway> gateways;

    public PaymentGatewayResolver(ObjectProvider<PaymentGateway> gateways) {
        this.gateways = gateways;
    }

    public PaymentGateway require(String expectedProvider) {
        PaymentGateway gateway = gateways.getIfAvailable();
        if (gateway == null) {
            throw new PaymentGatewayUnavailableException("No payment provider is configured");
        }
        if (expectedProvider != null && !gateway.providerName().equalsIgnoreCase(expectedProvider)) {
            throw new ResourceNotFoundException("PaymentGateway", expectedProvider);
        }
        return gateway;
    }
}
