package tn.exploretunisia.notification.domain;

/** Where a message is read: on the public site, or in the back office. One person may be both. */
public enum Audience {
    TRAVELER,
    PROVIDER,
    /** By email only. */
    STAFF
}
