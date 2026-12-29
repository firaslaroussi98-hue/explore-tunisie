package tn.exploretunisia.payment.rate.domain;

import tn.exploretunisia.commons.error.DomainException;

import java.util.Map;

public class UnusualRateException extends DomainException {

    private final int previous;

    public UnusualRateException(int previous) {
        super("EURO_RATE_UNUSUAL", "This is far from the last rate: look again, then confirm it");
        this.previous = previous;
    }

    @Override
    public Map<String, Object> facts() {
        return Map.of("previous", previous);
    }
}
