package tn.exploretunisia.payment.rate.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.payment.rate.application.port.out.EuroRates;
import tn.exploretunisia.payment.rate.domain.EuroRate;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class JdbcEuroRates implements EuroRates {

    private final JdbcClient jdbc;

    JdbcEuroRates(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void lock() {
        jdbc.sql("SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('euro-rate', 0))").query(Integer.class).single();
    }

    @Override
    public Optional<EuroRate> latest() {
        return list(1, 0).stream().findFirst();
    }

    @Override
    public List<EuroRate> list(int limit, long offset) {
        return jdbc.sql("SELECT millimes_per_euro, entered_at FROM euro_rate ORDER BY sequence DESC LIMIT ? OFFSET ?")
                .params(limit, offset).query(EuroRate.class).list();
    }

    @Override
    public long count() {
        return jdbc.sql("SELECT count(*) FROM euro_rate").query(Long.class).single();
    }

    @Override
    public void add(int millimesPerEuro, UUID by, Instant now) {
        jdbc.sql("INSERT INTO euro_rate (millimes_per_euro, entered_by, entered_at) VALUES (?, ?, ?)")
                .params(millimesPerEuro, by, now.atOffset(ZoneOffset.UTC)).update();
    }
}
