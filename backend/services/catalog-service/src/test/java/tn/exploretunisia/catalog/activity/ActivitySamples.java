package tn.exploretunisia.catalog.activity;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.exploretunisia.catalog.activity.domain.ActivityContent;
import tn.exploretunisia.catalog.activity.domain.ActivityText;
import tn.exploretunisia.catalog.activity.domain.CancellationPolicy;
import tn.exploretunisia.catalog.activity.domain.LanguageCode;
import tn.exploretunisia.catalog.activity.domain.Meal;
import tn.exploretunisia.catalog.activity.domain.PickupPlace;
import tn.exploretunisia.catalog.activity.domain.TextLanguage;
import tn.exploretunisia.catalog.activity.domain.Trip;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Complete versions and signed-in people for the tests. */
public final class ActivitySamples {

    private static final UUID CATEGORY = UUID.fromString("11111111-0000-0000-0000-000000000001");
    private static final UUID DESTINATION = UUID.fromString("22222222-0000-0000-0000-000000000001");

    private ActivitySamples() {
    }

    public static ActivityText text(String title) {
        return new ActivityText(title, "Summary", "Description", "The port", null, null, null, null, null);
    }

    public static ActivityContent content(Map<TextLanguage, ActivityText> texts, long price, UUID... photos) {
        return new ActivityContent(CATEGORY, DESTINATION, 120, 1, 8, price, null, null, CancellationPolicy.FLEXIBLE,
                Set.of(LanguageCode.FR), Set.of(), TextLanguage.FR, texts, List.of(photos), null, null, null);
    }

    public static ActivityContent content(String title, UUID... photos) {
        return content(Map.of(TextLanguage.FR, text(title)), 45_000, photos);
    }

    /** Two nights, three days. */
    public static ActivityText tripText(String title) {
        return new ActivityText(title, "Summary", "Description", "The port", null, null, null, "A tent in the dunes",
                List.of("To the camp", "By camel", "Back home"));
    }

    public static ActivityContent trip(Map<TextLanguage, ActivityText> texts, int minutes, UUID... photos) {
        return new ActivityContent(CATEGORY, DESTINATION, minutes, 1, 8, 900_000L, null, null, CancellationPolicy.TRIP,
                Set.of(LanguageCode.FR), Set.of(), TextLanguage.FR, texts, List.of(photos),
                new Trip(2, List.of(Set.of(Meal.DINNER), Set.of(Meal.BREAKFAST, Meal.LUNCH, Meal.DINNER))), 240,
                List.of(new PickupPlace("Douz", 30), new PickupPlace("Tozeur", 150)));
    }

    public static ActivityContent trip(String title, UUID... photos) {
        return trip(Map.of(TextLanguage.FR, tripText(title)), 57 * 60, photos);
    }

    public static ActivityContent emptyDraft() {
        return new ActivityContent(CATEGORY, DESTINATION, null, null, null, null, null, null, null, null, null,
                TextLanguage.FR, null, null, null, null, null);
    }

    /** As if it had been uploaded and checked. */
    public static UUID photo(JdbcClient jdbc, UUID activity) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO activity_photo (id, activity_id, status, upload_key, object_key, content_type, size_bytes, created_at)
                VALUES (?, ?, 'READY', ?, ?, 'image/jpeg', 1, now())""")
                .params(id, activity, "uploads/" + id, "photos/" + id).update();
        return id;
    }

    public static void signIn(UUID user, UUID provider) {
        Jwt.Builder token = Jwt.withTokenValue("test").header("alg", "none").subject(user.toString());
        if (provider != null) {
            token.claim("provider_id", provider.toString());
        }
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(token.build()));
    }
}
