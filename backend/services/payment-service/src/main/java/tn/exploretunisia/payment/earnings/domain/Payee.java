package tn.exploretunisia.payment.earnings.domain;

import java.util.UUID;

/** Who gets money from the site. */
public record Payee(Kind kind, UUID id) {

    public enum Kind {
        PROVIDER("Provider"),
        PARTNER("Partner");

        private final String label;

        Kind(String label) {
            this.label = label;
        }

        /** As the audit log names it. */
        public String label() {
            return label;
        }
    }

    public static Payee provider(UUID id) {
        return new Payee(Kind.PROVIDER, id);
    }

    public static Payee partner(UUID id) {
        return new Payee(Kind.PARTNER, id);
    }
}
