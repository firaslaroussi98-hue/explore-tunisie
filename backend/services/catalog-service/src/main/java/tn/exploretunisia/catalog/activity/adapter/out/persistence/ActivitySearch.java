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

    /** "cap bon" also finds what lies in that region. */
    private static final String IN_REGION = """
            place.region_id IN (SELECT r.id FROM region r
                 WHERE search_stems(concat_ws(' ', r.name_fr, r.name_ar, r.name_en)) @@ (SELECT search_word(:word%1$d)))""";
    /** The word stands in a SELECT of its own, or PostgreSQL would reduce it to its stem again for every activity. */
    private static final String EXACT = "(a.search_stems @@ (SELECT search_word(:word%1$d)) OR " + IN_REGION + ")";
    /** Three searches instead of three conditions joined by OR: comparing the spelling is slow without its index. */
    private static final String ALIKE = """
            a.id IN (SELECT x.id FROM activity x WHERE x.search_stems @@ (SELECT search_word(:word%1$d))
                     UNION ALL SELECT x.id FROM activity x WHERE (SELECT search_normal(:word%1$d)) <<%% x.search_words
                     UNION ALL SELECT x.id FROM activity x JOIN destination place ON place.id = x.destination_id WHERE """
            + " " + IN_REGION + ")";

    /** Where it begins, or else the middle of its destination. */
    private static final String LATITUDE = "coalesce(a.latitude, place.latitude)";
    private static final String LONGITUDE = "coalesce(a.longitude, place.longitude)";
    /** In kilometres, on a round earth: less than one percent off. */
    private static final String DISTANCE = """
            (12742 * asin(least(1, sqrt(power(sin(radians(%1$s - %3$s) / 2), 2)
                + cos(radians(%3$s)) * cos(radians(%1$s)) * power(sin(radians(%2$s - %4$s) / 2), 2)))))"""
            .formatted("CAST(" + LATITUDE + " AS float8)", "CAST(" + LONGITUDE + " AS float8)",
                    "(SELECT CAST(:latitude AS float8))", "(SELECT CAST(:longitude AS float8))");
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
        List<String> words = wordsOf(filter.text());
        Page<UUID> exact = page(look(filter, words, false), filter, page);
        if (exact.getTotalElements() > 0 || words.isEmpty()) {
            return exact;
        }
        acceptSpelledAlike();
        return page(look(filter, words, true), filter, page);
    }

    /** The total comes with the page: asking for it alone would do the whole search twice. */
    private Page<UUID> page(Found found, ActivitySearchFilter filter, Pageable page) {
        List<Hit> hits = jdbc.sql("SELECT a.id, count(*) OVER () AS total" + found.from() + " ORDER BY "
                        + (filter.near() == null ? found.best() : DISTANCE + ", ") + "a.published_at DESC, a.id LIMIT :size OFFSET :offset")
                .params(found.values()).param("size", page.getPageSize()).param("offset", page.getOffset())
                .query(Hit.class).list();
        long total = !hits.isEmpty() ? hits.getFirst().total() : page.getOffset() == 0 ? 0 : count(found);
        return new PageImpl<>(hits.stream().map(Hit::id).toList(), page, total);
    }

    private record Hit(UUID id, long total) {
    }

    private long count(Found found) {
        return jdbc.sql("SELECT count(*)" + found.from()).params(found.values()).query(Long.class).single();
    }

    /** The same activities as {@link #find}, for the map. What has no position anywhere is left out. */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<ActivityPosition> positions(ActivitySearchFilter filter) {
        List<String> words = wordsOf(filter.text());
        Found exact = look(filter, words, false);
        List<ActivityPosition> positions = positions(exact);
        // Exact answers without a position are still answers.
        if (!positions.isEmpty() || words.isEmpty() || count(exact) > 0) {
            return positions;
        }
        acceptSpelledAlike();
        return positions(look(filter, words, true));
    }

    private List<ActivityPosition> positions(Found found) {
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

    /** For the current transaction only. */
    private void acceptSpelledAlike() {
        jdbc.sql("SELECT set_config('pg_trgm.strict_word_similarity_threshold', ?, true)").param(SPELLED_ALIKE)
                .query(String.class).single();
    }

    /**
     * @param from   the end of a query, from FROM on
     * @param best   the start of an order: the best answer to the words first
     */
    private record Found(String from, Map<String, Object> values, String best) {
    }

    private Found look(ActivitySearchFilter filter, List<String> words, boolean tolerant) {
        List<String> conditions = new ArrayList<>(List.of("a.status = 'PUBLISHED'", """
                NOT EXISTS (SELECT 1 FROM provider_copy p
                             WHERE p.provider_id = a.provider_id AND p.status <> 'ACTIVE')""",
                "(a.nights = 0 AND a.duration_minutes < 1440 OR EXISTS (SELECT 1 FROM provider_copy p WHERE p.provider_id = a.provider_id AND p.stays_allowed))"));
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
        if (filter.withNights() != null) {
            conditions.add(filter.withNights() ? "a.nights > 0" : "a.nights = 0");
        }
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
            conditions.add((tolerant ? ALIKE : EXACT).formatted(i));
        }
        String found = " FROM activity a JOIN destination place ON place.id = a.destination_id WHERE " + String.join(" AND ", conditions);
        String best = words.isEmpty() ? "" : IntStream.range(0, words.size()).mapToObj(i -> tolerant
                        ? "strict_word_similarity((SELECT search_normal(:word" + i + ")), a.search_words)"
                        : "ts_rank(a.search_stems, (SELECT search_word(:word" + i + ")))")
                .collect(Collectors.joining(" + ", "", " DESC, "));
        return new Found(found, values, best);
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
