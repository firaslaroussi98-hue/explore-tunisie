package tn.exploretunisia.notification.application;

/** The same message twice: programs that show no HTML use the text. */
public record Email(String subject, String text, String html) {
}
