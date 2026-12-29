package tn.exploretunisia.catalog.activity.domain;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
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
 * @param trip        null for an activity without a night
 * @param bookingNoticeHours booking closes so long before the start; null for the usual time
 * @param pickup      where travelers are fetched, if at all
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActivityContent(UUID categoryId, UUID destinationId, Integer durationMinutes, Integer minParticipants,
                              Integer maxParticipants, Long priceAmount, BigDecimal latitude, BigDecimal longitude,
                              CancellationPolicy cancellationPolicy, Set<LanguageCode> languages, Set<String> tags,
                              TextLanguage originalLanguage, Map<TextLanguage, ActivityText> texts,
                              List<UUID> photos, Trip trip, Integer bookingNoticeHours, List<PickupPlace> pickup) {

    public static final int MAX_PHOTOS = 10;
    public static final int MAX_PICKUP_PLACES = 20;
    public static final String CURRENCY = "TND";
    static final int DAY = 24 * 60;

    public ActivityContent {
        Objects.requireNonNull(categoryId, "categoryId");
        Objects.requireNonNull(destinationId, "destinationId");
        Objects.requireNonNull(originalLanguage, "originalLanguage");
        languages = languages == null ? Set.of() : Set.copyOf(languages);
        tags = tags == null ? Set.of() : Set.copyOf(tags);
        photos = photos == null ? List.of() : photos.stream().distinct().toList();
        pickup = pickup == null ? List.of() : List.copyOf(pickup);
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
        if (pickup.stream().map(place -> place.place().toLowerCase(Locale.ROOT)).distinct().count() < pickup.size()) {
            throw new ActivityDomainException("PICKUP_REPEATED", "Each pickup place has its own name");
        }
        if (trip == null && texts.values().stream().anyMatch(ActivityText::describesTrip)) {
            throw new ActivityDomainException("NIGHTS_MISSING", "A programme and a place to sleep belong to a trip with nights");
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
        requireCompleteTrip();
    }

    private void requireCompleteTrip() {
        if (trip == null) {
            if (durationMinutes >= DAY) {
                throw new ActivityDomainException("NIGHTS_MISSING", "What lasts a day or longer has nights");
            }
            if (cancellationPolicy == CancellationPolicy.TRIP) {
                throw new ActivityDomainException("POLICY_ONLY_FOR_TRIPS", "This cancellation rule is only for trips with nights");
            }
            return;
        }
        if (!trip.fits(durationMinutes)) {
            throw new ActivityDomainException("NIGHTS_DO_NOT_FIT", "The number of nights does not fit the duration");
        }
        if (!texts.values().stream().allMatch(text -> text.describes(trip))) {
            throw new ActivityDomainException("TRIP_INCOMPLETE",
                    "A trip with nights says in each language where people sleep and what happens on each day");
        }
    }

    public int nights() {
        return trip == null ? 0 : trip.nights();
    }

    String titles() {
        return texts.values().stream().map(ActivityText::title).filter(Objects::nonNull)
                .collect(Collectors.joining("\n"));
    }

    String searchText() {
        return texts.values().stream()
                .flatMap(text -> Stream.concat(Stream.of(text.title(), text.summary(), text.description(), text.lodging()),
                        text.programme() == null ? Stream.of() : text.programme().stream()))
                .filter(Objects::nonNull).collect(Collectors.joining("\n"));
    }
}
