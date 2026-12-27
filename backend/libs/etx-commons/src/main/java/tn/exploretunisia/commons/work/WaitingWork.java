package tn.exploretunisia.commons.work;

/**
 * Work that waits for a person. notification-service tells the right part of the team once a day.
 *
 * @param name known to notification-service
 * @param sql  returns one row with one number
 */
public record WaitingWork(String name, String sql) {

    public static final String TOPIC = "operations.waiting.v1";
    public static final String COUNTED = "work.counted.v1";

    /** Only how many: what it is about is read after signing in. */
    public record Counted(String service, String work, int count) {
    }
}
