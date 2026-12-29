package tn.exploretunisia.catalog.activity.domain;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * The texts of an activity in one language. A blank field is a missing one.
 *
 * @param lodging   where people sleep; only for a trip with nights
 * @param programme of each day of such a trip; an empty one is not written yet
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActivityText(String title, String summary, String description, String meetingPoint, String included,
                           String excluded, String requirements, String lodging, List<String> programme) {

    public ActivityText {
        title = clean(title);
        summary = clean(summary);
        description = clean(description);
        meetingPoint = clean(meetingPoint);
        included = clean(included);
        excluded = clean(excluded);
        requirements = clean(requirements);
        lodging = clean(lodging);
        programme = programme == null || programme.stream().allMatch(day -> clean(day) == null) ? null
                : programme.stream().map(day -> day == null ? "" : day.strip()).toList();
    }

    boolean blank() {
        return programme == null && fields().allMatch(field -> field.apply(this) == null);
    }

    /** Title, summary, description and meeting point; the rest is optional. */
    boolean complete() {
        return title != null && summary != null && description != null && meetingPoint != null;
    }

    /** Nothing that the other text says is missing here. */
    boolean covers(ActivityText other) {
        return fields().allMatch(field -> field.apply(other) == null || field.apply(this) != null)
                && writtenDays() >= other.writtenDays();
    }

    /** The whole programme and where people sleep. */
    boolean describes(Trip trip) {
        return lodging != null && programme != null && programme.size() == trip.days() && writtenDays() == trip.days();
    }

    boolean describesTrip() {
        return lodging != null || programme != null;
    }

    private long writtenDays() {
        return programme == null ? 0 : programme.stream().filter(day -> !day.isEmpty()).count();
    }

    private static Stream<Function<ActivityText, String>> fields() {
        return Stream.of(ActivityText::title, ActivityText::summary, ActivityText::description,
                ActivityText::meetingPoint, ActivityText::included, ActivityText::excluded,
                ActivityText::requirements, ActivityText::lodging);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
