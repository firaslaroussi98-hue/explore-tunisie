package tn.exploretunisia.catalog.rating.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.catalog.rating.domain.Rating;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Repository
public class ReviewCopies {

    private final JdbcClient jdbc;

    public ReviewCopies(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Does nothing when a newer version is already here. */
    public void saveUnlessOlder(UUID reviewId, long version, UUID activityId, Integer rating, boolean visible) {
        jdbc.sql("""
                        INSERT INTO review_copy (review_id, activity_id, rating, visible, version)
                        VALUES (?, ?, ?, ?, ?)
                        ON CONFLICT (review_id) DO UPDATE
                           SET activity_id = EXCLUDED.activity_id, rating = EXCLUDED.rating,
                               visible = EXCLUDED.visible, version = EXCLUDED.version
                         WHERE review_copy.version <= EXCLUDED.version
                        """)
                .params(reviewId, activityId, rating, visible, version)
                .update();
    }

    /** Only activities that have reviews. */
    public Map<UUID, Rating> of(Collection<UUID> activityIds) {
        Map<UUID, Rating> found = new HashMap<>();
        if (!activityIds.isEmpty()) {
            jdbc.sql("""
                            SELECT activity_id, round(avg(rating), 2) AS average, count(*) AS total
                              FROM review_copy WHERE visible AND activity_id IN (:ids) GROUP BY activity_id
                            """)
                    .param("ids", activityIds)
                    .query(row -> {
                        found.put(row.getObject("activity_id", UUID.class),
                                new Rating(row.getDouble("average"), row.getLong("total")));
                    });
        }
        return found;
    }
}
