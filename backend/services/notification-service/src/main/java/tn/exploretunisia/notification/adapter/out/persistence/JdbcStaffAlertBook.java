package tn.exploretunisia.notification.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.notification.application.StaffAlertBook;
import tn.exploretunisia.notification.domain.StaffProblem;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.OptionalInt;

@Repository
class JdbcStaffAlertBook implements StaffAlertBook {

    private static final String DUE = " FROM staff_alert WHERE problem = ? AND waiting > 0 AND (told_at IS NULL OR told_at <= ?)";

    private final JdbcClient jdbc;

    JdbcStaffAlertBook(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void add(StaffProblem problem) {
        jdbc.sql("""
                INSERT INTO staff_alert (problem, waiting) VALUES (?, 1)
                ON CONFLICT (problem) DO UPDATE SET waiting = staff_alert.waiting + 1""").param(problem.name()).update();
    }

    @Override
    public void solved(StaffProblem problem) {
        jdbc.sql("UPDATE staff_alert SET waiting = 0 WHERE problem = ? AND waiting > 0").param(problem.name()).update();
    }

    @Override
    public boolean isDue(StaffProblem problem, Instant toldBefore) {
        return jdbc.sql("SELECT count(*)" + DUE).params(problem.name(), at(toldBefore)).query(Long.class).single() > 0;
    }

    @Override
    public OptionalInt take(StaffProblem problem, Instant toldBefore, Instant now) {
        Integer waiting = jdbc.sql("SELECT waiting" + DUE + " FOR UPDATE").params(problem.name(), at(toldBefore))
                .query(Integer.class).optional().orElse(null);
        if (waiting == null) {
            return OptionalInt.empty();
        }
        jdbc.sql("UPDATE staff_alert SET waiting = 0, told_at = ? WHERE problem = ?").params(at(now), problem.name()).update();
        return OptionalInt.of(waiting);
    }

    private static OffsetDateTime at(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
