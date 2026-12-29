package tn.exploretunisia.notification.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import tn.exploretunisia.notification.domain.NotificationDetails;
import tn.exploretunisia.notification.domain.NotificationType;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

/** Writes an email in French, Arabic or English from {@code messages/email_*.properties}. */
@Component
public class EmailWriter {

    private static final ZoneId TUNISIA = ZoneId.of("Africa/Tunis");
    private static final Map<String, Locale> LOCALES = Map.of("fr", Locale.of("fr", "TN"), "ar", Locale.of("ar", "TN"),
            "en", Locale.UK);

    private final String siteUrl;
    private final String siteName;
    private final String contact;

    public EmailWriter(@Value("${etx.site.url}") String siteUrl, @Value("${etx.site.name}") String siteName,
                       @Value("${etx.site.contact-email}") String contact) {
        this.siteUrl = siteUrl.replaceAll("/+$", "");
        this.siteName = siteName;
        this.contact = contact.strip();
    }

    /** @param wanted French when empty or unknown */
    public Email write(NotificationType type, NotificationDetails details, String wanted) {
        String language = wanted != null && LOCALES.containsKey(wanted) ? wanted : "fr";
        ResourceBundle texts = ResourceBundle.getBundle("messages/email", Locale.of(language),
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
        String subject = texts.getString(type + ".subject") + " - " + siteName;
        String message = texts.getString(textKey(type, details)).replace("{site}", siteName);
        if (type == NotificationType.BOOKING_CANCELLED) {
            message += "\n\n" + texts.getString(refundKey(details));
        }
        Map<String, String> facts = facts(type, details, texts, LOCALES.get(language));
        String link = siteUrl + path(type, details, language);
        String action = texts.getString("action." + actionKey(type, details));
        String footer = texts.getString("footer").replace("{site}", siteName)
                + (contact.isEmpty() ? "" : " " + texts.getString("footer.contact").replace("{contact}", contact));
        return new Email(subject, text(message, facts, action, link, footer),
                html(language, subject, message, facts, action, link, footer));
    }

    private static String textKey(NotificationType type, NotificationDetails details) {
        boolean cancelled = type == NotificationType.BOOKING_CANCELLED && details.cancelledBy() != null;
        return type + ".text" + (cancelled ? "." + details.cancelledBy() : "");
    }

    private static String actionKey(NotificationType type, NotificationDetails details) {
        if (type == NotificationType.REVIEW_REMINDER) {
            return "REVIEW";
        }
        return details.bookingId() == null ? type.audience().name() : "BOOKING";
    }

    private static String refundKey(NotificationDetails details) {
        if (details.amount() == null) {
            return "refund.unpaid";
        }
        return details.amount() == 0 ? "refund.nothing" : "refund.amount";
    }

    private static Map<String, String> facts(NotificationType type, NotificationDetails details, ResourceBundle texts, Locale locale) {
        Map<String, String> facts = new LinkedHashMap<>();
        if (details.activityTitle() != null) {
            facts.put(texts.getString("fact.activity"), details.activityTitle());
        }
        if (details.startAt() != null) {
            facts.put(texts.getString("fact.date"), DateTimeFormatter.ofPattern(texts.getString("date.pattern"), locale)
                    .format(details.startAt().atZone(TUNISIA)));
        }
        if (details.participants() != null) {
            facts.put(texts.getString("fact.people"), String.valueOf(details.participants()));
        }
        if (details.amount() != null && details.amount() > 0) {
            facts.put(texts.getString("fact.amount"), amount(details.amount(), details.currency(), locale));
        }
        if (details.until() != null) {
            facts.put(texts.getString(type == NotificationType.PROVIDER_DOCUMENTS_REMINDER ? "fact.documents-until" : "fact.until"), DateTimeFormatter.ofPattern(texts.getString("date.pattern"), locale)
                    .format(details.until().atZone(TUNISIA)));
        }
        if (details.count() != null) {
            facts.put(texts.getString("fact.count"), String.valueOf(details.count()));
        }
        if (details.work() != null) {
            details.work().forEach((work, waiting) -> facts.put(texts.getString("work." + work), String.valueOf(waiting)));
        }
        return facts;
    }

    /** 90000 millimes is 90 dinars: exact, and never a floating point number. */
    private static String amount(long minorUnits, String currency, Locale locale) {
        int decimals = Currency.getInstance(currency).getDefaultFractionDigits();
        NumberFormat format = NumberFormat.getNumberInstance(locale);
        format.setMinimumFractionDigits(decimals);
        format.setMaximumFractionDigits(decimals);
        return format.format(BigDecimal.valueOf(minorUnits, decimals)) + " " + currency;
    }

    private static String path(NotificationType type, NotificationDetails details, String language) {
        return switch (type) {
            case PROVIDER_BOOKING_CONFIRMED, PROVIDER_BOOKING_CANCELLED ->
                    "/backoffice/" + language + "/sessions/" + details.scheduleId();
            case ACTIVITY_APPROVED, ACTIVITY_REJECTED, ACTIVITY_SUSPENDED, ACTIVITY_REINSTATED ->
                    "/backoffice/" + language + "/activities/" + details.activityId();
            case PROVIDER_APPROVED, PROVIDER_REJECTED, PROVIDER_CHANGES_REQUESTED, PROVIDER_SUSPENDED,
                 PROVIDER_REACTIVATED, PROVIDER_DOCUMENTS_REMINDER -> "/backoffice/" + language + "/application";
            case PROVIDER_STAYS_APPROVED, PROVIDER_STAYS_REJECTED, PROVIDER_STAYS_CHANGES_REQUESTED, PROVIDER_STAYS_WITHDRAWN,
                 PROVIDER_STAYS_REMINDER -> "/backoffice/" + language + "/stays";
            case PARTNER_ACCEPTED, PARTNER_REFUSED, PARTNER_SUSPENDED, PARTNER_REACTIVATED, PARTNER_BANK_DETAILS_CHANGED ->
                    "/backoffice/" + language + "/partner";
            case PROVIDER_NAME_ACCEPTED, PROVIDER_NAME_REFUSED -> "/backoffice/" + language + "/profile";
            case PROVIDER_BANK_DETAILS_CHANGED -> "/backoffice/" + language + "/earnings";
            case ACCOUNT_CLOSED -> "/" + language;
            case STAFF_EVENT_GIVEN_UP, STAFF_EMAIL_GIVEN_UP -> "/backoffice/" + language + "/admin/failures";
            case STAFF_REFUND_TO_HANDLE -> "/backoffice/" + language + "/finance/refunds";
            case STAFF_PAYMENT_TO_CHECK -> "/backoffice/" + language + "/finance/payments";
            case STAFF_DISK_NEARLY_FULL, STAFF_WORK_WAITING -> "/backoffice/" + language;
            case REVIEW_REMINDER -> "/" + language + "/bookings/" + details.bookingId() + "/review";
            default -> "/" + language + "/bookings/" + details.bookingId();
        };
    }

    private static String text(String message, Map<String, String> facts, String action, String link, String footer) {
        StringBuilder text = new StringBuilder(message).append("\n\n");
        facts.forEach((name, value) -> text.append(name).append(" : ").append(value).append('\n'));
        return text.append('\n').append(action).append(" :\n").append(link).append("\n\n-- \n").append(footer).append('\n')
                .toString();
    }

    /** Providers write the titles, so everything is escaped. Mail programs only understand inline styles. */
    private static String html(String language, String subject, String message, Map<String, String> facts, String action,
                               String link, String footer) {
        StringBuilder rows = new StringBuilder();
        facts.forEach((name, value) -> rows.append("<tr><td style=\"padding:6px 0;color:#53656b;vertical-align:top\">")
                .append(escape(name)).append("</td><td style=\"padding:6px 16px;font-weight:600\"><bdi>")
                .append(escape(value)).append("</bdi></td></tr>"));
        return """
                <!DOCTYPE html>
                <html lang="%1$s" dir="%2$s">
                <head><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>%3$s</title></head>
                <body style="margin:0;background:#f3f6f6;color:#12262c;font-family:Arial,sans-serif;font-size:16px;line-height:1.5">
                <div dir="%2$s" style="max-width:560px;margin:0 auto;padding:24px;background:#ffffff">
                <p>%4$s</p>
                <table role="presentation" style="border-collapse:collapse">%5$s</table>
                <p style="margin:24px 0"><a href="%6$s" style="display:inline-block;padding:12px 20px;background:#0b4a5a;color:#ffffff;text-decoration:none">%7$s</a></p>
                <p style="font-size:13px;color:#53656b">%8$s</p>
                </div>
                </body>
                </html>
                """.formatted(language, "ar".equals(language) ? "rtl" : "ltr", escape(subject),
                escape(message).replace("\n\n", "</p><p>"), rows, escape(link), escape(action), escape(footer));
    }

    private static String escape(String text) {
        return HtmlUtils.htmlEscape(text, "UTF-8");
    }
}
