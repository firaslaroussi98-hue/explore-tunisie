package tn.exploretunisia.assistant.domain;

import java.util.List;

/** A region or a destination of the site, with its names in the three languages. */
public record Place(Kind kind, String slug, List<String> names) {

    public enum Kind { REGION, DESTINATION }
}
