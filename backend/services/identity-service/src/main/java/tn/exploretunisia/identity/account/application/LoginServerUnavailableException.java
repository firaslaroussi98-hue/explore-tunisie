package tn.exploretunisia.identity.account.application;

public class LoginServerUnavailableException extends RuntimeException {

    public LoginServerUnavailableException(Throwable cause) {
        super("The login server did not answer", cause);
    }
}
