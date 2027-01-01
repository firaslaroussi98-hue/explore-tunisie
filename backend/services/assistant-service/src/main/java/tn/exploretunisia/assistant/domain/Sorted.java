package tn.exploretunisia.assistant.domain;

/**
 * What the model chose. Nothing here is shown to anybody: every value is checked first.
 *
 * @param topic "search", the name of an answer, or "none"
 * @param place as it stands in the message
 * @param when  a word of {@link When}
 */
public record Sorted(String topic, String theme, String place, int people, int maxPrice, String when) {
}
