package tn.exploretunisia.catalog.activity.domain;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Everything a provider writes about an activity, and everything staff approve at once. Stored as one JSON
 * document. A draft may be incomplete, so a value that is still missing is null.
 *
 * @param priceAmount per person, in millimes; the site charges in TND only
 * @param languages   spoken during the activity
 * @param photos      in the order they are shown; the first is the cover
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActivityContent(UUID categoryId, UUID destinationId, Integer durationMinutes, Integer minParticipants,
                              Integer maxParticipants, Long priceAmount, BigDecimal latitude, BigDecimal longitude,
                              CancellationPolicy cancellationPolicy, Set<LanguageCode> languages, Set<String> tags,
                              TextLanguage originalLanguage, Map<TextLanguage, ActivityText> texts,
                              List<UUID> photos) {

    public static final int MAX_PHOTOS = 10;
    public static final String CURRENCY = "TND";

    public ActivityContent {
        Objects.requireNonNull(categoryId, "categoryId");
        Objects.requireNonNull(destinationId, "destinationId");
        Objects.requireNonNull(originalLanguage, "originalLanguage");
        languages = languages == null ? Set.of() : Set.copyOf(languages);
        tags = tags == null ? Set.of() : Set.copyOf(tags);
        photos = photos == null ? List.of() : photos.stream().distinct().toList();
        Map<TextLanguage, ActivityText> written = new EnumMap<>(TextLanguage.class);
        if (texts != null) {
            texts.forEach((language, text) -> {
                if (text != null && !text.blank()) {
                    written.put(language, text);
                }
            });
        }
        texts = Map.copyOf(written);
    }

    /**
     * For what a provider writes now. Not in the constructor, because it also reads stored versions: a
     * stricter rule must never make an old one unreadable.
     */
    void requireConsistent() {
        if (photos.size() > MAX_PHOTOS) {
            throw new ActivityDomainException("TOO_MANY_PHOTOS", "At most " + MAX_PHOTOS + " photos");
        }
        if (minParticipants != null && maxParticipants != null && maxParticipants < minParticipants) {
            throw new ActivityDomainException("INVALID_GROUP_SIZE", "maxParticipants must be >= minParticipants");
        }
        if ((latitude == null) != (longitude == null)) {
            throw new ActivityDomainException("INVALID_POSITION", "Latitude and longitude go together");
        }
    }

    /** The text in the language the provider writes in, or null in a new draft. */
    public ActivityText original() {
        return texts.get(originalLanguage);
    }

    /** What staff and travelers need before they can look at an activity. */
    void requireComplete() {
        boolean factsMissing = Stream.of(durationMinutes, minParticipants, maxParticipants, priceAmount,
                cancellationPolicy).anyMatch(Objects::isNull);
        if (factsMissing || priceAmount <= 0 || durationMinutes <= 0 || minParticipants <= 0 || languages.isEmpty()
                || photos.isEmpty() || original() == null || !original().complete()) {
            throw new ActivityDomainException("ACTIVITY_INCOMPLETE",
                    "An activity needs its texts in one language, its facts, a price, a language and a photo");
        }
        // A half translated page would mix two languages, so a translation is whole or absent.
        if (!texts.values().stream().allMatch(text -> text.covers(original()))) {
            throw new ActivityDomainException("TRANSLATION_INCOMPLETE",
                    "A translation needs every text that the original has");
        }
    }

    String titles() {
        return texts.values().stream().map(ActivityText::title).filter(Objects::nonNull)
                .collect(Collectors.joining("\n"));
    }

    String searchText() {
        return texts.values().stream()
                .flatMap(text -> Stream.of(text.title(), text.summary(), text.description()))
                .filter(Objects::nonNull).collect(Collectors.joining("\n"));
    }
}
