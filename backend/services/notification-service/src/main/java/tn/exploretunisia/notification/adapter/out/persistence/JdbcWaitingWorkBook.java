package tn.exploretunisia.notification.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.notification.application.WaitingWorkBook;
import tn.exploretunisia.notification.domain.StaffWork;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.Map;

@Repository
class JdbcWaitingWorkBook implements WaitingWorkBook {

    private final JdbcClient jdbc;

    JdbcWaitingWorkBook(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(String service, StaffWork work, int waiting, Instant countedAt) {
        jdbc.sql("""
                        INSERT INTO waiting_work (service, work, waiting, counted_at) VALUES (?, ?, ?, ?)
                        ON CONFLICT (service, work) DO UPDATE SET waiting = EXCLUDED.waiting, counted_at = EXCLUDED.counted_at
                         WHERE waiting_work.counted_at < EXCLUDED.counted_at""")
                .params(service, work.name(), waiting, countedAt.atOffset(ZoneOffset.UTC)).update();
    }

    @Override
    public Map<StaffWork, Integer> countedSince(Instant start) {
        Map<StaffWork, Integer> waiting = new EnumMap<>(StaffWork.class);
        jdbc.sql("SELECT work, sum(waiting) AS waiting FROM waiting_work WHERE counted_at >= ? AND waiting > 0 GROUP BY work")
                .param(start.atOffset(ZoneOffset.UTC))
                .query(row -> {
                    waiting.put(StaffWork.valueOf(row.getString("work")), row.getInt("waiting"));
                });
        return waiting;
    }

    @Override
    public boolean isTold(String role, LocalDate day) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM staff_digest WHERE role = ? AND sent_on >= ?)").params(role, day)
                .query(Boolean.class).single();
    }

    @Override
    public boolean markTold(String role, LocalDate day) {
        return jdbc.sql("""
                        INSERT INTO staff_digest (role, sent_on) VALUES (?, ?)
                        ON CONFLICT (role) DO UPDATE SET sent_on = EXCLUDED.sent_on WHERE staff_digest.sent_on < EXCLUDED.sent_on""")
                .params(role, day).update() == 1;
    }
}
