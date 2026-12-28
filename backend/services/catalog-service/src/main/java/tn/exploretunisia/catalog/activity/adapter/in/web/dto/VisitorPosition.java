package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Where somebody is, like {@code 36.85,11.09}. Two decimals are about one kilometre: more is refused. It comes in a header, because
 * addresses end up in logs and in the history of the browser.
 */
public record VisitorPosition(BigDecimal latitude, BigDecimal longitude) {

    public static final String HEADER = "X-Visitor-Position";

    private static final Pattern FORM = Pattern.compile("(-?\\d{1,2}(?:\\.\\d{1,2})?),(-?\\d{1,3}(?:\\.\\d{1,2})?)");

    /** Spring calls it for the header; what it throws becomes a 400. Only the sender reads it, and it is not logged. */
    public static VisitorPosition valueOf(String text) {
        Matcher parts = FORM.matcher(text);
        if (parts.matches()) {
            VisitorPosition position = new VisitorPosition(new BigDecimal(parts.group(1)), new BigDecimal(parts.group(2)));
            if (position.latitude.abs().intValue() < 90 && position.longitude.abs().intValue() < 180) {
                return position;
            }
        }
        throw new IllegalArgumentException("Not a position with two decimals at most");
    }
}
