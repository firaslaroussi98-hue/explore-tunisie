package tn.exploretunisia.payment.earnings.adapter.in.web;

import tn.exploretunisia.payment.earnings.application.EarningsService.Statement;
import tn.exploretunisia.payment.earnings.domain.LedgerEntry;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.stream.Collectors;

/** A statement that Excel and LibreOffice open correctly: UTF-8 with its mark, semicolons, and amounts in dinars. */
final class StatementWriter {

    static final List<String> LANGUAGES = List.of("fr", "ar", "en");
    private static final List<String> COLUMNS = List.of("date", "what", "outing", "booking", "note", "amount", "balance");
    private static final ZoneId TUNISIA = ZoneId.of("Africa/Tunis");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(TUNISIA);

    private StatementWriter() {
    }

    static String write(Statement statement, String language) {
        ResourceBundle texts = ResourceBundle.getBundle("messages/statement", Locale.of(language),
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append(COLUMNS.stream().map(column -> quoted(texts.getString("column." + column))).collect(Collectors.joining(";"))).append("\r\n");
        long balance = statement.before();
        csv.append(row(texts.getString("before"), balance, language));
        for (LedgerEntry entry : statement.entries()) {
            balance = Math.addExact(balance, entry.amount());
            csv.append(String.join(";", day(entry.occurredAt()), quoted(what(entry, texts)), day(entry.activityAt()),
                    entry.bookingId() == null ? "" : entry.bookingId().toString(), quoted(entry.note()),
                    dinars(entry.amount(), language), dinars(balance, language))).append("\r\n");
        }
        return csv.append(row(texts.getString("after"), balance, language)).toString();
    }

    private static String row(String text, long balance, String language) {
        return ";" + quoted(text) + ";;;;;" + dinars(balance, language) + "\r\n";
    }

    private static String what(LedgerEntry entry, ResourceBundle texts) {
        String what = texts.getString(entry.type().name());
        if (entry.percent() != null) {
            return what + " " + entry.percent() + " %";
        }
        return entry.accountDigits() == null ? what : what + " …" + entry.accountDigits();
    }

    private static String day(Instant moment) {
        return moment == null ? "" : DAY.format(moment);
    }

    /** Exact, and never a floating point number. */
    private static String dinars(long millimes, String language) {
        String amount = BigDecimal.valueOf(millimes, 3).toPlainString();
        return "fr".equals(language) ? amount.replace('.', ',') : amount;
    }

    /** A text that starts like a formula would be run by the spreadsheet. */
    static String quoted(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        String safe = "=+-@\t\r\n".indexOf(text.charAt(0)) >= 0 ? "'" + text : text;
        return '"' + safe.replace("\"", "\"\"").replaceAll("[\\r\\n]+", " ") + '"';
    }
}
