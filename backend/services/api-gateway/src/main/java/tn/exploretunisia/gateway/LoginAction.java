package tn.exploretunisia.gateway;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** What the login page is opened for, besides signing in. Nothing else that a caller sends reaches Keycloak. */
enum LoginAction {

    /** Ask for the password again, also when the login server still knows the person. */
    LOGIN("prompt", "login"),
    PASSWORD("kc_action", "UPDATE_PASSWORD"),
    EMAIL("kc_action", "UPDATE_EMAIL");

    static final String PARAMETER = "action";

    private final String name;
    private final String value;

    LoginAction(String name, String value) {
        this.name = name;
        this.value = value;
    }

    static Optional<LoginAction> of(String wanted) {
        return Arrays.stream(values()).filter(action -> action.name().toLowerCase(Locale.ROOT).equals(wanted)).findFirst();
    }

    void addTo(Map<String, Object> parameters) {
        parameters.put(name, value);
    }
}
