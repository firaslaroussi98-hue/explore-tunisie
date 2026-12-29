package tn.exploretunisia.payment.rate.application.port.out;

import tn.exploretunisia.payment.rate.domain.EuroRate;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Rates are added, never changed. */
public interface EuroRates {

    /** One person after the other, until the transaction ends. */
    void lock();

    Optional<EuroRate> latest();

    /** The newest first. */
    List<EuroRate> list(int limit, long offset);

    long count();

    void add(int millimesPerEuro, UUID by, Instant now);
}
