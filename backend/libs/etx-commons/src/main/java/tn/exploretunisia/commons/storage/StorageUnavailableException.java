package tn.exploretunisia.commons.storage;

public class StorageUnavailableException extends RuntimeException {

    public StorageUnavailableException(Throwable cause) {
        super("The file storage did not answer correctly", cause);
    }
}
