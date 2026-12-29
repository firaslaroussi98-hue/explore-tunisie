package tn.exploretunisia.payment.earnings.domain;

import java.math.BigInteger;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Where a provider or a hotel wants the money: a Tunisian account, because all amounts are in dinars.
 *
 * @param iban TN59 and the 20 digits of the RIB
 */
public record BankAccount(String holder, String iban) {

    private static final Pattern RIB = Pattern.compile("[0-9]{20}");
    private static final Pattern IBAN = Pattern.compile("TN59[0-9]{20}");
    /** Names of people and companies in any alphabet. */
    private static final Pattern HOLDER = Pattern.compile("[\\p{L}\\p{M}\\p{N}][\\p{L}\\p{M}\\p{N} .,'’&()/-]{1,99}");
    private static final BigInteger CHECK = BigInteger.valueOf(97);

    /** @param number a RIB or an IBAN, with or without spaces */
    public static BankAccount of(String holder, String number) {
        String name = holder.strip();
        if (!HOLDER.matcher(name).matches()) {
            throw EarningsException.invalidHolder();
        }
        String typed = number.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        String iban = RIB.matcher(typed).matches() ? "TN59" + typed : typed;
        // The last two digits of a RIB check the others, so a wrong digit is noticed before money is sent.
        if (!IBAN.matcher(iban).matches() || new BigInteger(iban.substring(4)).mod(CHECK).signum() != 0
                || iban.substring(4).chars().allMatch(digit -> digit == '0')) {
            throw EarningsException.invalidAccount();
        }
        return new BankAccount(name, iban);
    }

    public String lastDigits() {
        return iban.substring(iban.length() - 4);
    }

    /** Never the number in a log. */
    @Override
    public String toString() {
        return "BankAccount[…" + lastDigits() + "]";
    }
}
