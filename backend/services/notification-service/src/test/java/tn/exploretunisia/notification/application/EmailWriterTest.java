package tn.exploretunisia.notification.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tn.exploretunisia.notification.domain.NotificationDetails;
import tn.exploretunisia.notification.domain.NotificationType;
import tn.exploretunisia.notification.domain.StaffWork;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class EmailWriterTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final NotificationDetails BOOKING = new NotificationDetails(ID, ID, null, "Kayak",
            Instant.parse("2027-01-10T08:30:00Z"), 3, 45_500L, "TND", null, null, null, null);

    private final EmailWriter writer = new EmailWriter("https://site.test/", "Explore Tunisia", "contact@site.test");

    /** A missing text would leave an email unsent for two days. */
    @ParameterizedTest
    @ValueSource(strings = {"fr", "ar", "en"})
    void everyEmailCanBeWrittenInEveryLanguage(String language) {
        for (NotificationType type : NotificationType.values()) {
            if (type.isEmailed()) {
                for (String who : new String[]{null, "TRAVELER", "PROVIDER", "SUPPORT"}) {
                    Email email = writer.write(type, BOOKING.withCancelledBy(who), language);
                    assertThat(email.subject() + email.text()).as(type + " " + language)
                            .doesNotContain("{", "}").contains("Explore Tunisia");
                }
            }
        }
    }

    @Test
    void theThreeFilesHaveTheSameTexts() throws IOException {
        assertThat(texts("ar").stringPropertyNames()).isEqualTo(texts("fr").stringPropertyNames());
        assertThat(texts("en").stringPropertyNames()).isEqualTo(texts("fr").stringPropertyNames());
    }

    @Test
    void theConfirmationSaysWhatWasBookedInTunisianTime() {
        Email email = writer.write(NotificationType.BOOKING_CONFIRMED, BOOKING, "fr");
        assertThat(email.subject()).isEqualTo("Votre réservation est confirmée - Explore Tunisia");
        assertThat(email.text()).contains("Kayak", "dimanche 10 janvier 2027 à 09:30", " : 3", "45,500 TND",
                "https://site.test/fr/bookings/" + ID);
    }

    @Test
    void arabicIsReallyRightToLeft() {
        Email email = writer.write(NotificationType.BOOKING_CONFIRMED, BOOKING, "ar");
        assertThat(email.html()).contains("<html lang=\"ar\" dir=\"rtl\">", "<bdi>Kayak</bdi>");
        assertThat(email.subject()).contains("حجزك مؤكد");
        assertThat(email.text()).contains("09:30", "/ar/bookings/");
    }

    @Test
    void aCancellationSaysWhoAndWhatComesBack() {
        assertThat(cancelled("PROVIDER", 45_500L)).contains("Le prestataire a annulé", "vous est remboursé", "45,500 TND");
        assertThat(cancelled("TRAVELER", 0L)).contains("Vous avez annulé", "rien n’est remboursé").doesNotContain("TND");
        assertThat(cancelled("TRAVELER", null)).contains("Aucun paiement").doesNotContain("TND");
    }

    @Test
    void aTitleIsNeverCode() {
        NotificationDetails hostile = NotificationDetails.ofActivity(ID, "<img src=x onerror=alert(1)>");
        assertThat(writer.write(NotificationType.ACTIVITY_REJECTED, hostile, "fr").html())
                .doesNotContain("<img").contains("&lt;img");
    }

    @Test
    void aProviderGoesToTheirSpaceAndAnUnknownLanguageIsFrench() {
        assertThat(writer.write(NotificationType.PROVIDER_BOOKING_CONFIRMED, BOOKING.withAmount(null, null), null).text())
                .contains("https://site.test/backoffice/fr/sessions/" + ID, "Kayak");
        assertThat(writer.write(NotificationType.PROVIDER_REJECTED, NotificationDetails.none(), "de").text())
                .contains("https://site.test/backoffice/fr/application");
    }

    @Test
    void theInvitationToReviewOpensTheForm() {
        assertThat(writer.write(NotificationType.REVIEW_REMINDER, BOOKING.withAmount(null, null), "fr").text())
                .contains("Kayak", "30 jours", "Donner mon avis", "https://site.test/fr/bookings/" + ID + "/review");
    }

    @Test
    void aClosedAccountCanBeRestoredForAWhile() {
        NotificationDetails details = NotificationDetails.ofDeadline(Instant.parse("2027-12-27T10:00:00Z"));
        assertThat(writer.write(NotificationType.ACCOUNT_CLOSED, details, "fr").text())
                .contains("Votre compte est fermé", "27 décembre 2027", "https://site.test/fr\n").doesNotContain("null");
        assertThat(writer.write(NotificationType.ACCOUNT_CLOSED, details, "ar").text()).contains("أغلق حسابك", "2027");
    }

    @Test
    void theTeamIsToldHowManyAndNothingElse() {
        String text = writer.write(NotificationType.STAFF_REFUND_TO_HANDLE, NotificationDetails.ofCount(4), null).text();
        assertThat(text).contains("Des remboursements", "Nombre : 4", "https://site.test/backoffice/fr/finance/refunds");
    }

    @Test
    void theTeamReadsOnceADayWhatWaits() {
        for (StaffWork work : StaffWork.values()) {
            for (String language : new String[]{"fr", "ar", "en"}) {
                assertThat(writer.write(NotificationType.STAFF_WORK_WAITING, NotificationDetails.ofWork(Map.of(work.name(), 7)), language).text())
                        .contains(" : 7", "/backoffice/" + language);
            }
        }
    }

    @Test
    void aForgottenApplicationSaysUntilWhenItsDocumentsStay() {
        assertThat(writer.write(NotificationType.PROVIDER_DOCUMENTS_REMINDER, NotificationDetails.ofDeadline(Instant.parse("2027-12-27T10:00:00Z")), "fr").text())
                .contains("Documents gardés jusqu’au : lundi 27 décembre 2027", "/backoffice/fr/application").doesNotContain("Restauration");
    }

    @Test
    void everyEmailSaysHowToReachUs() {
        assertThat(writer.write(NotificationType.BOOKING_IN_DOUBT, BOOKING.withAmount(null, null), "fr").text())
                .contains("contact@site.test", "https://site.test/fr/bookings/" + ID);
        assertThat(new EmailWriter("https://site.test", "X", "").write(NotificationType.BOOKING_BACK_ON, BOOKING, "fr").text())
                .doesNotContain("{contact}", "Pour nous écrire");
    }

    private String cancelled(String who, Long refund) {
        return writer.write(NotificationType.BOOKING_CANCELLED, BOOKING.withCancelledBy(who).withAmount(refund, "TND"), "fr").text();
    }

    private static Properties texts(String language) throws IOException {
        Properties texts = new Properties();
        try (var in = new InputStreamReader(EmailWriterTest.class.getResourceAsStream("/messages/email_" + language + ".properties"),
                StandardCharsets.UTF_8)) {
            texts.load(in);
        }
        return texts;
    }
}
