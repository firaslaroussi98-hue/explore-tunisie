package tn.exploretunisia.booking.activity.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.booking.activity.domain.ActivityCopy;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ActivityCopies {

    private static final String SELECT = """
            SELECT a.activity_id, a.provider_id, a.status, a.title, a.duration_minutes, a.min_participants,
                   a.max_participants, a.price_amount, a.price_currency, a.cancellation_policy,
                   coalesce(p.status <> 'ACTIVE', false)
                       OR EXISTS (SELECT 1 FROM provider_pause s WHERE s.provider_id = a.provider_id AND s.paused_until > now()) AS provider_away
              FROM activity_copy a LEFT JOIN provider_copy p ON p.provider_id = a.provider_id
             WHERE a.activity_id IN (:ids)""";

    private final JdbcClient jdbc;

    public ActivityCopies(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<ActivityCopy> find(UUID activityId) {
        return findAll(List.of(activityId)).stream().findFirst();
    }

    public List<ActivityCopy> findAll(Collection<UUID> activityIds) {
        return activityIds.isEmpty() ? List.of()
                : jdbc.sql(SELECT).param("ids", activityIds).query(ActivityCopy.class).list();
    }

    public Optional<String> statusOf(UUID activityId) {
        return jdbc.sql("SELECT status FROM activity_copy WHERE activity_id = ?").param(activityId).query(String.class).optional();
    }

    public Optional<String> statusOfProvider(UUID providerId) {
        return jdbc.sql("SELECT status FROM provider_copy WHERE provider_id = ?").param(providerId).query(String.class).optional();
    }

    /** @return false when a newer version is already here */
    public boolean saveUnlessOlder(ActivityCopy activity, long version) {
        return jdbc.sql("""
                        INSERT INTO activity_copy (activity_id, provider_id, status, title, duration_minutes,
                            min_participants, max_participants, price_amount, price_currency, cancellation_policy, version)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT (activity_id) DO UPDATE
                           SET provider_id = EXCLUDED.provider_id, status = EXCLUDED.status, title = EXCLUDED.title,
                               duration_minutes = EXCLUDED.duration_minutes, min_participants = EXCLUDED.min_participants,
                               max_participants = EXCLUDED.max_participants, price_amount = EXCLUDED.price_amount,
                               price_currency = EXCLUDED.price_currency,
                               cancellation_policy = EXCLUDED.cancellation_policy, version = EXCLUDED.version
                         WHERE activity_copy.version <= EXCLUDED.version
                        """)
                .params(activity.activityId(), activity.providerId(), activity.status(), activity.title(),
                        activity.durationMinutes(), activity.minParticipants(), activity.maxParticipants(),
                        activity.priceAmount(), activity.priceCurrency(), activity.cancellationPolicy(), version)
                .update() == 1;
    }

    public boolean saveProviderUnlessOlder(UUID providerId, String status, long version) {
        return jdbc.sql("""
                        INSERT INTO provider_copy (provider_id, status, version) VALUES (?, ?, ?)
                        ON CONFLICT (provider_id) DO UPDATE SET status = EXCLUDED.status, version = EXCLUDED.version
                         WHERE provider_copy.version <= EXCLUDED.version
                        """)
                .params(providerId, status, version).update() == 1;
    }
}
