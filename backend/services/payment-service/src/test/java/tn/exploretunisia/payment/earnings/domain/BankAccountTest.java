package tn.exploretunisia.payment.earnings.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BankAccountTest {

    private static final String IBAN = "TN5910006035183598478831";

    @ParameterizedTest
    @ValueSource(strings = {"10006035183598478831", "10 006 0351835984788 31", "TN59 1000 6035 1835 9847 8831", "tn5910006035183598478831"})
    void aRibAndAnIbanAreTheSameAccount(String typed) {
        BankAccount account = BankAccount.of(" Amel Ben Ali ", typed);
        assertThat(account.iban()).isEqualTo(IBAN);
        assertThat(account.holder()).isEqualTo("Amel Ben Ali");
        assertThat(account.toString()).contains("8831").doesNotContain("Amel", "1000603518359");
    }

    @ParameterizedTest
    @ValueSource(strings = {"10006035183598478832", "10006035183598487831", "1000603518359847883", "TN5810006035183598478831",
            "FR7630006000011234567890189", "00000000000000000000", "١٠٠٠٦٠٣٥١٨٣٥٩٨٤٧٨٨٣١", "abc"})
    void aWrongDigitIsNoticed(String typed) {
        assertThatThrownBy(() -> BankAccount.of("Amel Ben Ali", typed)).isInstanceOf(EarningsException.class)
                .hasMessageNotContaining(typed);
    }

    @Test
    void theNameIsAName() {
        assertThat(BankAccount.of("شركة الياسمين", IBAN).holder()).isEqualTo("شركة الياسمين");
        assertThat(BankAccount.of("L'Étoile & Fils (S.A.R.L)", IBAN).holder()).startsWith("L'");
        for (String wrong : new String[]{" ", "A", "=1+1", "<b>Amel</b>", "Amel\nBen", "x".repeat(101)}) {
            assertThatThrownBy(() -> BankAccount.of(wrong, IBAN)).as(wrong).isInstanceOf(EarningsException.class);
        }
    }
}
