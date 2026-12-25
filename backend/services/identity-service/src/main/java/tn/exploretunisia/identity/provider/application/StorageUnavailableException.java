package tn.exploretunisia.identity.provider.application;

public class StorageUnavailableException extends RuntimeException {

    public StorageUnavailableException(Throwable cause) {
        super("The document storage did not answer correctly", cause);
    }
}
