package tn.exploretunisia.testsupport;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.exploretunisia.commons.history.HistoryLog;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** For the database test of every service that keeps the earlier versions of its records. */
public interface HistoryContract {

    /** @param withoutHistory tables that only grow, hold copies of another service, or are technical */
    record HistoryTools(HistoryLog history, JdbcClient jdbc, PlatformTransactionManager transactions, Set<String> withoutHistory) {
    }

    /** They could not be erased after the year that is promised, so they never enter the history. */
    Set<String> PERSONAL = Set.of("email", "first_name", "last_name", "contact_name", "contact_phone", "contact_email", "phone",
            "address", "registration_number", "comment", "reply_text", "reason", "decision_reason", "moderation_notes",
            "reply_notes", "checkout_url", "error_message", "reporter_id", "rating");
    Set<String> TECHNICAL = Set.of("outbox_event", "processed_event", "failed_event", "audit_log", "record_history",
            "flyway_schema_history");

    HistoryTools historyTools();

    @Test
    default void everyTableKeepsItsHistoryOrIsKnownNotTo() {
        HistoryTools tools = historyTools();
        List<String> tables = tools.jdbc().sql("""
                SELECT c.relname FROM pg_class c WHERE c.relnamespace = 'public'::regnamespace AND c.relkind = 'r'
                   AND c.relname <> 'history_probe' AND NOT EXISTS (
                       SELECT 1 FROM pg_trigger t JOIN pg_proc p ON p.oid = t.tgfoid
                        WHERE t.tgrelid = c.oid AND p.proname = 'keep_history')""").query(String.class).list();
        assertThat(tables).filteredOn(table -> !TECHNICAL.contains(table)).as("tables without a history")
                .containsExactlyInAnyOrderElementsOf(tools.withoutHistory());
    }

    @Test
    default void personalColumnsNeverEnterTheHistory() {
        HistoryTools tools = historyTools();
        record Column(String name, String trigger) {
        }
        List<Column> columns = tools.jdbc().sql("""
                SELECT a.attname AS name, pg_get_triggerdef(t.oid) AS trigger
                  FROM pg_trigger t JOIN pg_proc p ON p.oid = t.tgfoid AND p.proname = 'keep_history'
                  JOIN pg_attribute a ON a.attrelid = t.tgrelid AND a.attnum > 0 AND NOT a.attisdropped""").query(Column.class).list();
        assertThat(columns).isNotEmpty();
        assertThat(columns).filteredOn(column -> PERSONAL.contains(column.name()))
                .allSatisfy(column -> assertThat(column.trigger()).contains("'" + column.name() + "'"));
    }

    @Test
    default void theDatabaseKeepsEveryEarlierVersionWithItsTimeAndItsAuthor() {
        HistoryTools tools = historyTools();
        JdbcClient jdbc = tools.jdbc();
        jdbc.sql("DROP TABLE IF EXISTS history_probe").update();
        jdbc.sql("""
                CREATE TABLE history_probe (id UUID PRIMARY KEY, title TEXT, phone TEXT, version BIGINT DEFAULT 0,
                    created_at TIMESTAMPTZ DEFAULT now())""").update();
        jdbc.sql("""
                CREATE TRIGGER history_probe_history AFTER UPDATE OR DELETE ON history_probe
                    FOR EACH ROW EXECUTE FUNCTION keep_history('id', 'phone')""").update();
        UUID id = UUID.randomUUID();
        UUID person = UUID.randomUUID();
        jdbc.sql("INSERT INTO history_probe (id, title, phone) VALUES (?, 'first', '+216 20 000 000')").param(id).update();
        AuditLogContract.signIn(person);
        try {
            var transaction = new TransactionTemplate(tools.transactions());
            transaction.executeWithoutResult(status ->
                    jdbc.sql("UPDATE history_probe SET title = 'second' WHERE id = ?").param(id).update());
            transaction.executeWithoutResult(status ->
                    jdbc.sql("UPDATE history_probe SET version = version + 1 WHERE id = ?").param(id).update());
            transaction.executeWithoutResult(status ->
                    jdbc.sql("UPDATE history_probe SET phone = '+216 20 000 001' WHERE id = ?").param(id).update());
        } finally {
            SecurityContextHolder.clearContext();
        }
        new TransactionTemplate(tools.transactions()).executeWithoutResult(status ->
                jdbc.sql("DELETE FROM history_probe WHERE id = ?").param(id).update());

        List<HistoryLog.Version> versions = tools.history().find(
                new HistoryLog.Filter("history_probe", id.toString(), null, null, null), 0, 10).items();
        assertThat(versions).as("newest first; a new version number alone is no change").hasSize(3);
        assertThat(versions).extracting(HistoryLog.Version::operation).containsExactly("DELETE", "UPDATE", "UPDATE");
        assertThat(versions).extracting(HistoryLog.Version::changedBy).as("the job has no name").containsExactly(null, person, person);
        assertThat(versions.get(2).data()).containsEntry("title", "first").doesNotContainKey("phone");
        assertThat(versions.get(2).changed()).containsExactly("title");
        assertThat(versions.get(1).data()).containsEntry("title", "second").doesNotContainKey("phone");
        assertThat(versions.get(1).changed()).as("it says that the phone changed, not what it was").containsExactly("phone");
        assertThat(versions.get(1).validFrom()).isEqualTo(versions.get(2).validTo());
        assertThat(versions.get(2).validFrom()).isBeforeOrEqualTo(versions.get(2).validTo());

        assertThat(tools.history().find(new HistoryLog.Filter("history_probe", null, person, null, null), 0, 10).totalElements())
                .isEqualTo(2);
        for (String change : List.of("UPDATE record_history SET data = '{}'", "DELETE FROM record_history", "TRUNCATE record_history")) {
            assertThatThrownBy(() -> jdbc.sql(change).update()).as(change)
                    .isInstanceOf(DataAccessException.class).hasMessageContaining("append-only");
        }
    }
}
