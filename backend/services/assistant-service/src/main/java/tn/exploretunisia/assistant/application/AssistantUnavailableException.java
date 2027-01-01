package tn.exploretunisia.assistant.application;

/** The page then offers the normal search. */
public class AssistantUnavailableException extends RuntimeException {

    private final String code;

    public AssistantUnavailableException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
