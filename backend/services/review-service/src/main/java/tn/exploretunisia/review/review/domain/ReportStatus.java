package tn.exploretunisia.review.review.domain;

public enum ReportStatus {
    OPEN,
    /** Staff read it and left the text online. */
    KEPT,
    /** Staff read it and took the text offline. */
    REMOVED
}
