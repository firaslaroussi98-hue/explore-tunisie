package tn.exploretunisia.commons.history;

import org.springframework.jdbc.core.simple.JdbcClient;
import tn.exploretunisia.commons.web.PageResponse;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Reads the earlier versions of the records. The database writes them itself, see the function {@code keep_history}. */
public class HistoryLog {

    /**
     * @param validFrom empty when the record is older than the history and does not say when it was made
     * @param changedBy who ended this version; empty for the system
     * @param changed   the names of what changed, also of personal details, which {@code data} never contains
     */
    public record Version(String table, String recordId, String operation, Instant validFrom, Instant validTo, UUID changedBy,
                          List<String> changed, Map<String, Object> data) {
    }

    /** Every part is optional. @param until not included */
    public record Filter(String table, String recordId, UUID changedBy, Instant from, Instant until) {
    }

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public HistoryLog(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** Newest first. */
    public PageResponse<Version> find(Filter filter, int page, int size) {
        List<Object> values = new ArrayList<>();
        StringBuilder where = new StringBuilder(" FROM record_history WHERE true");
        add(where, values, " AND table_name = ?", filter.table());
        add(where, values, " AND row_id = ?", filter.recordId());
        add(where, values, " AND changed_by = ?", filter.changedBy());
        add(where, values, " AND valid_to >= ?", utc(filter.from()));
        add(where, values, " AND valid_to < ?", utc(filter.until()));
        long total = jdbc.sql("SELECT count(*)" + where).params(values).query(Long.class).single();
        values.add(size);
        values.add((long) page * size);
        List<Version> versions = jdbc.sql("SELECT *" + where + " ORDER BY valid_to DESC, id DESC LIMIT ? OFFSET ?").params(values)
                .query((row, n) -> {
                    Timestamp from = row.getTimestamp("valid_from");
                    return new Version(row.getString("table_name"), row.getString("row_id"), row.getString("operation"),
                            from == null ? null : from.toInstant(), row.getTimestamp("valid_to").toInstant(),
                            row.getObject("changed_by", UUID.class), List.of((String[]) row.getArray("changed").getArray()),
                            json.readValue(row.getString("data"), new TypeReference<>() {
                            }));
                }).list();
        return PageResponse.of(versions, page, size, total);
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
