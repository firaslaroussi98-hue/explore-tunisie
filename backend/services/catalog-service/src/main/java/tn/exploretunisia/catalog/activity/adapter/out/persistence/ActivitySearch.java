package tn.exploretunisia.catalog.activity.adapter.out.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityPosition;
import tn.exploretunisia.catalog.activity.application.ActivitySearchFilter;
import tn.exploretunisia.catalog.activity.application.Near;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Finds public activities. Every word must be found, in any of the three languages. Only when nothing has
 * them all are words accepted that are merely spelled alike: a search without mistakes stays exact.
 */
@Repository
public class ActivitySearch {

    private static final ZoneId TUNISIA = ZoneId.of("Africa/Tunis");
    private static final int MAX_WORDS = 8;
    /** From 0 to 1. Finds "kayk" and "plonjee", but not "plate" for "plage"; ActivitySearchIT holds it in place. */
    private static final String SPELLED_ALIKE = "0.36";
    private static final Pattern BETWEEN_WORDS = Pattern.compile("[^\\p{L}\\p{M}\\p{N}]+");

    /** Where it begins, or else the middle of its destination. */
    private static final String LATITUDE = "coalesce(a.latitude, place.latitude)";
    private static final String LONGITUDE = "coalesce(a.longitude, place.longitude)";
    /** In kilometres, on a round earth: less than one percent off. */
    private static final String DISTANCE = """
            (12742 * asin(least(1, sqrt(power(sin(radians(%1$s - :latitude) / 2), 2)
                + cos(radians(:latitude)) * cos(radians(%1$s)) * power(sin(radians(%2$s - :longitude) / 2), 2)))))"""
            .formatted(LATITUDE, LONGITUDE);
    /** A map with more marks than this helps nobody; the list still has them all. */
    private static final int MAX_MARKS = 5000;

    private final JdbcClient jdbc;
    private final Clock clock;

    public ActivitySearch(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** In a transaction, because the tolerance is set for the current one only. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Page<UUID> find(ActivitySearchFilter filter, Pageable page) {
        Found found = found(filter);
        long total = found.total();
        if (total <= page.getOffset()) {
            return new PageImpl<>(List.of(), page, total);
        }
        List<UUID> ids = jdbc.sql("SELECT a.id" + found.from() + " ORDER BY " + (filter.near() == null ? found.best() : DISTANCE + ", ")
                        + "a.published_at DESC, a.id LIMIT :size OFFSET :offset")
                .params(found.values()).param("size", page.getPageSize()).param("offset", page.getOffset())
                .query(UUID.class).list();
        return new PageImpl<>(ids, page, total);
    }

    /** The same activities as {@link #find}, for the map. What has no position anywhere is left out. */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<ActivityPosition> positions(ActivitySearchFilter filter) {
        Found found = found(filter);
        return jdbc.sql("SELECT a.id, " + LATITUDE + " AS latitude, " + LONGITUDE + " AS longitude, a.latitude IS NULL AS of_place"
                        + found.from() + " AND " + LATITUDE + " IS NOT NULL ORDER BY a.published_at DESC, a.id LIMIT " + MAX_MARKS)
                .params(found.values()).query(ActivityPosition.class).list();
    }

    /** In whole kilometres, for those that have a position. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Map<UUID, Integer> distances(Collection<UUID> activities, Near near) {
        Map<UUID, Integer> distances = new HashMap<>();
        if (!activities.isEmpty()) {
            jdbc.sql("SELECT a.id, round(" + DISTANCE + ")::int AS km FROM activity a JOIN destination place ON place.id = a.destination_id"
                            + " WHERE a.id IN (:activities) AND " + LATITUDE + " IS NOT NULL")
                    .param("activities", activities).param("latitude", near.latitude()).param("longitude", near.longitude())
                    .query(row -> {
                        distances.put(row.getObject("id", UUID.class), row.getInt("km"));
                    });
        }
        return distances;
    }

    private Found found(ActivitySearchFilter filter) {
        List<String> words = wordsOf(filter.text());
        Found exact = look(filter, words, false);
        if (exact.total() > 0 || words.isEmpty()) {
            return exact;
        }
        jdbc.sql("SELECT set_config('pg_trgm.strict_word_similarity_threshold', ?, true)").param(SPELLED_ALIKE)
                .query(String.class).single();
        return look(filter, words, true);
    }

    /**
     * @param from   the end of a query, from FROM on
     * @param best   the start of an order: the best answer to the words first
     */
    private record Found(String from, Map<String, Object> values, String best, long total) {
    }

    private Found look(ActivitySearchFilter filter, List<String> words, boolean tolerant) {
        List<String> conditions = new ArrayList<>(List.of("a.status = 'PUBLISHED'", """
                NOT EXISTS (SELECT 1 FROM provider_copy p
                             WHERE p.provider_id = a.provider_id AND p.status <> 'ACTIVE')"""));
        Map<String, Object> values = new HashMap<>();
        add(conditions, values, "a.category_id = :category", "category", filter.categoryId());
        add(conditions, values, "place.region_id = :region", "region", filter.regionId());
        add(conditions, values, "a.destination_id = :destination", "destination", filter.destinationId());
        add(conditions, values, "a.provider_id = :provider", "provider", filter.providerId());
        add(conditions, values, "a.price_amount >= :minPrice", "minPrice", filter.minPrice());
        add(conditions, values, "a.price_amount <= :maxPrice", "maxPrice", filter.maxPrice());
        add(conditions, values, "a.duration_minutes >= :minDuration", "minDuration", filter.minDuration());
        add(conditions, values, "a.duration_minutes <= :maxDuration", "maxDuration", filter.maxDuration());
        add(conditions, values, "a.max_participants >= :people", "people", filter.people());
        add(conditions, values, """
                EXISTS (SELECT 1 FROM activity_language l WHERE l.activity_id = a.id AND l.language = :language)""",
                "language", filter.language() == null ? null : filter.language().name());
        if (filter.date() != null) {
            Instant dayStart = filter.date().atStartOfDay(TUNISIA).toInstant();
            Instant now = clock.instant();
            values.put("from", dayStart.atOffset(ZoneOffset.UTC));
            values.put("now", now.atOffset(ZoneOffset.UTC));
            values.put("until", filter.date().plusDays(1).atStartOfDay(TUNISIA).toInstant().atOffset(ZoneOffset.UTC));
            values.put("places", filter.people() == null ? 1 : filter.people());
            conditions.add("""
                    EXISTS (SELECT 1 FROM session_copy s WHERE s.activity_id = a.id AND s.status = 'OPEN'
                               AND s.booking_closes_at > :now
                               AND s.start_at >= :from AND s.start_at < :until AND s.remaining >= :places
                               AND a.max_participants - s.reserved >= :places)""");
        }
        if (filter.near() != null) {
            values.put("latitude", filter.near().latitude());
            values.put("longitude", filter.near().longitude());
            values.put("within", filter.near().withinKm());
            conditions.add(DISTANCE + " <= :within");
        }
        for (int i = 0; i < words.size(); i++) {
            values.put("word" + i, words.get(i));
            // "cap bon" also finds what lies in that region.
            conditions.add("""
                    (a.search_stems @@ search_word(:word%1$d) OR place.region_id IN (SELECT r.id FROM region r
                         WHERE search_stems(concat_ws(' ', r.name_fr, r.name_ar, r.name_en)) @@ search_word(:word%1$d))%2$s)""".formatted(i,
                    tolerant ? " OR search_normal(:word%d) <<%% a.search_words".formatted(i) : ""));
        }
        String found = " FROM activity a JOIN destination place ON place.id = a.destination_id WHERE " + String.join(" AND ", conditions);
        long total = jdbc.sql("SELECT count(*)" + found).params(values).query(Long.class).single();
        String best = words.isEmpty() ? "" : IntStream.range(0, words.size()).mapToObj(i -> tolerant
                        ? "strict_word_similarity(search_normal(:word" + i + "), a.search_words)"
                        : "ts_rank(a.search_stems, search_word(:word" + i + "))")
                .collect(Collectors.joining(" + ", "", " DESC, "));
        return new Found(found, values, best, total);
    }

    private static void add(List<String> conditions, Map<String, Object> values, String condition, String name,
                            Object value) {
        if (value != null) {
            conditions.add(condition);
            values.put(name, value);
        }
    }

    /**
     * Without what is no word at all, such as a vowel sign on its own. Words like "the" are left out as well,
     * unless there is nothing else: "été" means summer, but it is also "been".
     */
    private List<String> wordsOf(String text) {
        if (text == null) {
            return List.of();
        }
        List<Word> words = BETWEEN_WORDS.splitAsStream(text).filter(word -> !word.isEmpty()).distinct().limit(MAX_WORDS)
                .map(word -> jdbc.sql("SELECT :word AS text, search_normal(:word) AS normal, search_ignores(:word) AS ignored")
                        .param("word", word).query(Word.class).single())
                .filter(word -> !word.normal().isBlank()).toList();
        List<Word> telling = words.stream().filter(word -> !word.ignored()).toList();
        return (telling.isEmpty() ? words : telling).stream().map(Word::text).toList();
    }

    private record Word(String text, String normal, boolean ignored) {
    }
}
