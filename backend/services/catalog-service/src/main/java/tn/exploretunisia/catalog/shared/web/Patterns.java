package tn.exploretunisia.catalog.shared.web;

/** For the requests about categories and destinations. */
public interface Patterns {

    /** The last part of an address: small letters, digits and single hyphens. */
    String ADDRESS = "[a-z0-9]+(-[a-z0-9]+)*";
    /** Empty, or an https address without spaces or quotes. */
    String LINK = "(https://[^\\s\"'<>\\\\]+)?";
    /** One line: the search text keeps each name on its own line. */
    String ONE_LINE = "[^\\r\\n]*";
}
