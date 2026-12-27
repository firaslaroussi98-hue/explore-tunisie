package tn.exploretunisia.commons.audit;

import org.springframework.jdbc.core.simple.JdbcClient;
import tn.exploretunisia.commons.web.PageResponse;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Reads what {@link AuditRecorder} wrote. There is nothing to change here, by design. */
public class AuditLog {

    /** @param actorId the person who decided */
    public record Entry(UUID id, Instant occurredAt, UUID actorId, String action, String targetType, String targetId, String detail) {
    }

    /** Every part is optional. @param until not included */
    public record Filter(UUID actor, String action, String target, Instant from, Instant until, Position after) {

        public Filter(UUID actor, String action, String target, Instant from, Instant until) {
            this(actor, action, target, from, until, null);
        }
    }

    /**
     * The last entry that the reader already has. With it the logs of all services can be read as one: the order is the
     * same everywhere, also for entries of the same moment.
     */
    public record Position(Instant occurredAt, UUID id) {
    }

    private final JdbcClient jdbc;

    public AuditLog(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Newest first. */
    public PageResponse<Entry> find(Filter filter, int page, int size) {
        List<Object> values = new ArrayList<>();
        StringBuilder where = new StringBuilder(" FROM audit_log WHERE true");
        add(where, values, " AND actor_id = ?", filter.actor());
        add(where, values, " AND action = ?", filter.action());
        add(where, values, " AND target_id = ?", filter.target());
        add(where, values, " AND occurred_at >= ?", utc(filter.from()));
        add(where, values, " AND occurred_at < ?", utc(filter.until()));
        if (filter.after() != null) {
            where.append(" AND (occurred_at, id) < (?, ?)");
            values.add(utc(filter.after().occurredAt()));
            values.add(filter.after().id());
        }
        long total = jdbc.sql("SELECT count(*)" + where).params(values).query(Long.class).single();
        values.add(size);
        values.add((long) page * size);
        List<Entry> entries = jdbc.sql("SELECT id, occurred_at, actor_id, action, target_type, target_id, detail" + where
                        + " ORDER BY occurred_at DESC, id DESC LIMIT ? OFFSET ?").params(values)
                .query((row, n) -> new Entry(row.getObject("id", UUID.class), row.getTimestamp("occurred_at").toInstant(),
                        row.getObject("actor_id", UUID.class), row.getString("action"), row.getString("target_type"),
                        row.getString("target_id"), row.getString("detail"))).list();
        return PageResponse.of(entries, page, size, total);
    }

    /** Only fixed pieces of SQL come here; what the reader typed is always a parameter. */
    private static void add(StringBuilder where, List<Object> values, String condition, Object value) {
        if (value != null) {
            where.append(condition);
            values.add(value);
        }
    }

    private static Object utc(Instant moment) {
        return moment == null ? null : moment.atOffset(ZoneOffset.UTC);
    }
}
