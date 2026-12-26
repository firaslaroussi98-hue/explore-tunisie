package tn.exploretunisia.catalog.activity.domain;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.function.Function;
import java.util.stream.Stream;

/** The texts of an activity in one language. A blank field is a missing one. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActivityText(String title, String summary, String description, String meetingPoint, String included,
                           String excluded, String requirements) {

    public ActivityText {
        title = clean(title);
        summary = clean(summary);
        description = clean(description);
        meetingPoint = clean(meetingPoint);
        included = clean(included);
        excluded = clean(excluded);
        requirements = clean(requirements);
    }


    boolean blank() {
        return fields().allMatch(field -> field.apply(this) == null);
    }

    /** Title, summary, description and meeting point; the rest is optional. */
    boolean complete() {
        return title != null && summary != null && description != null && meetingPoint != null;
    }

    /** Nothing that the other text says is missing here. */
    boolean covers(ActivityText other) {
        return fields().allMatch(field -> field.apply(other) == null || field.apply(this) != null);
    }

    private static Stream<Function<ActivityText, String>> fields() {
        return Stream.of(ActivityText::title, ActivityText::summary, ActivityText::description,
                ActivityText::meetingPoint, ActivityText::included, ActivityText::excluded,
                ActivityText::requirements);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
