package tn.exploretunisia.booking.activity.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.booking.activity.domain.ActivityCopy;
import tn.exploretunisia.booking.activity.domain.PickupPlace;
import tools.jackson.databind.json.JsonMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ActivityCopies {

    /** As in the search of catalog-service, an outing of a whole day or longer needs the licence too: old ones have no number of nights. */
    private static final String SELECT = """
            SELECT a.activity_id, a.provider_id, a.status, a.title, a.duration_minutes, a.min_participants,
                   a.max_participants, a.price_amount, a.price_currency, a.cancellation_policy, a.nights, a.notice_hours, a.pickup,
                   coalesce(p.status <> 'ACTIVE', false)
                       OR EXISTS (SELECT 1 FROM provider_pause s WHERE s.provider_id = a.provider_id AND s.paused_until > now())
                       OR (a.nights > 0 OR a.duration_minutes >= 1440) AND NOT coalesce(p.stays_allowed, false) AS provider_away
              FROM activity_copy a LEFT JOIN provider_copy p ON p.provider_id = a.provider_id
             WHERE a.activity_id IN (:ids)""";

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public ActivityCopies(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    private ActivityCopy read(ResultSet row, int n) throws SQLException {
        return new ActivityCopy(row.getObject("activity_id", UUID.class), row.getObject("provider_id", UUID.class), row.getString("status"),
                row.getString("title"), row.getInt("duration_minutes"), row.getInt("min_participants"), row.getInt("max_participants"),
                row.getLong("price_amount"), row.getString("price_currency"), row.getString("cancellation_policy"),
                row.getBoolean("provider_away"), row.getInt("nights"), row.getObject("notice_hours", Integer.class),
                List.of(json.readValue(row.getString("pickup"), PickupPlace[].class)));
    }

    public Optional<ActivityCopy> find(UUID activityId) {
        return findAll(List.of(activityId)).stream().findFirst();
    }

    public List<ActivityCopy> findAll(Collection<UUID> activityIds) {
        return activityIds.isEmpty() ? List.of()
                : jdbc.sql(SELECT).param("ids", activityIds).query(this::read).list();
    }

    public Optional<String> statusOf(UUID activityId) {
        return jdbc.sql("SELECT status FROM activity_copy WHERE activity_id = ?").param(activityId).query(String.class).optional();
    }

    public Optional<ProviderState> stateOfProvider(UUID providerId) {
        return jdbc.sql("SELECT status, stays_allowed FROM provider_copy WHERE provider_id = ?").param(providerId)
                .query(ProviderState.class).optional();
    }

    public record ProviderState(String status, boolean staysAllowed) {
    }

    /** Its provider is suspended, or lacks the licence that this trip with nights needs. */
    public boolean isInDoubtForItsProvider(UUID activityId) {
        return jdbc.sql("""
                        SELECT EXISTS (SELECT 1 FROM activity_copy a LEFT JOIN provider_copy p ON p.provider_id = a.provider_id
                                        WHERE a.activity_id = ? AND (p.status = 'SUSPENDED' OR (a.nights > 0 OR a.duration_minutes >= 1440) AND NOT coalesce(p.stays_allowed, false)))""")
                .param(activityId).query(Boolean.class).single();
    }

    /** @return false when a newer version is already here */
    public boolean saveUnlessOlder(ActivityCopy activity, long version) {
        return jdbc.sql("""
                        INSERT INTO activity_copy (activity_id, provider_id, status, title, duration_minutes,
                            min_participants, max_participants, price_amount, price_currency, cancellation_policy, nights,
                            notice_hours, pickup, version)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?)
                        ON CONFLICT (activity_id) DO UPDATE
                           SET provider_id = EXCLUDED.provider_id, status = EXCLUDED.status, title = EXCLUDED.title,
                               duration_minutes = EXCLUDED.duration_minutes, min_participants = EXCLUDED.min_participants,
                               max_participants = EXCLUDED.max_participants, price_amount = EXCLUDED.price_amount,
                               price_currency = EXCLUDED.price_currency,
                               cancellation_policy = EXCLUDED.cancellation_policy, nights = EXCLUDED.nights,
                               notice_hours = EXCLUDED.notice_hours, pickup = EXCLUDED.pickup, version = EXCLUDED.version
                         WHERE activity_copy.version <= EXCLUDED.version
                        """)
                .params(activity.activityId(), activity.providerId(), activity.status(), activity.title(),
                        activity.durationMinutes(), activity.minParticipants(), activity.maxParticipants(),
                        activity.priceAmount(), activity.priceCurrency(), activity.cancellationPolicy(), activity.nights(),
                        activity.noticeHours(), json.writeValueAsString(activity.pickup()), version)
                .update() == 1;
    }

    public boolean saveProviderUnlessOlder(UUID providerId, String status, boolean staysAllowed, long version) {
        return jdbc.sql("""
                        INSERT INTO provider_copy (provider_id, status, stays_allowed, version) VALUES (?, ?, ?, ?)
                        ON CONFLICT (provider_id) DO UPDATE SET status = EXCLUDED.status, stays_allowed = EXCLUDED.stays_allowed, version = EXCLUDED.version
                         WHERE provider_copy.version <= EXCLUDED.version
                        """)
                .params(providerId, status, staysAllowed, version).update() == 1;
    }
}
