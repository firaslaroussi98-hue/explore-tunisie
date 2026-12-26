package tn.exploretunisia.catalog.activity.application;

/** Resized copies of the private photos. */
public interface PhotoCopies {

    record Links(String small, String medium, String large) {
    }

    /** Addresses that only we can make: nobody can ask for another file or another size. */
    Links links(String objectKey);

    /** @return false when the file is not an image that can be shown */
    boolean canShow(String objectKey);
}
