package tn.exploretunisia.catalog.activity.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * What only an activity with nights has. Its programme and where people sleep are texts, so they are in {@link ActivityText}.
 *
 * @param meals included on each day, from the first to the last
 */
public record Trip(int nights, List<Set<Meal>> meals) {

    public static final int MAX_NIGHTS = 29;

    /** One entry for each day, also when nothing was said about it. */
    public Trip {
        List<Set<Meal>> days = new ArrayList<>();
        for (int day = 0; day <= nights; day++) {
            Set<Meal> served = meals == null || day >= meals.size() ? null : meals.get(day);
            days.add(served == null ? Set.of() : Set.copyOf(served));
        }
        meals = List.copyOf(days);
    }

    int days() {
        return nights + 1;
    }

    /** From Friday evening to Saturday morning is one night, and so is from Friday morning to Saturday evening. */
    boolean fits(int minutes) {
        return Math.abs(minutes - nights * ActivityContent.DAY) < ActivityContent.DAY;
    }
}
