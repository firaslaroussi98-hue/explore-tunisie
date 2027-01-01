package tn.exploretunisia.assistant.domain;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** The answers that we wrote. Their words are in the translations of the site, so a new one is added in both. */
public enum Answer {
    PAY_HOW, PAY_FAILED, EUROS, CANCEL_HOW, REFUND_AMOUNT, PROVIDER_CANCELS, BOOKING_CLOSES, CHANGE_BOOKING, NO_EMAIL, PASSWORD, REVIEW, CONTACT,
    /** An order to book, cancel or pay for the visitor. */
    CANNOT_DO;

    public static Optional<Answer> of(String topic) {
        return Arrays.stream(values()).filter(one -> one.name().toLowerCase(Locale.ROOT).equals(topic)).findFirst();
    }
}
