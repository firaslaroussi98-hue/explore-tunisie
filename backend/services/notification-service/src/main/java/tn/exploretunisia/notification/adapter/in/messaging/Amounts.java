package tn.exploretunisia.notification.adapter.in.messaging;

import java.math.BigDecimal;
import java.util.Currency;

/** Shows amounts carried in minor units: 90000 TND millimes becomes "90.000". */
final class Amounts {

    private Amounts() {
    }

    static String format(Long minorUnits, String currency) {
        if (minorUnits == null || currency == null) {
            return "";
        }
        return BigDecimal.valueOf(minorUnits, Currency.getInstance(currency).getDefaultFractionDigits()).toPlainString();
    }
}
