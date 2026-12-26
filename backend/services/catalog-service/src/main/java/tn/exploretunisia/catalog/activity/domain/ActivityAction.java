package tn.exploretunisia.catalog.activity.domain;

/** What happened to an activity, for its history. */
public enum ActivityAction {
    CREATED,
    SUBMITTED,
    WITHDRAWN,
    APPROVED,
    REJECTED,
    DISCARDED,
    SUSPENDED,
    REINSTATED,
    ARCHIVED
}
