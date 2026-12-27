package tn.exploretunisia.payment.earnings.adapter.in.web;

import org.junit.jupiter.api.Test;
import tn.exploretunisia.payment.earnings.application.EarningsService.Statement;
import tn.exploretunisia.payment.earnings.domain.LedgerEntry;
import tn.exploretunisia.payment.earnings.domain.LedgerEntry.Type;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StatementWriterTest {

    private static final UUID BOOKING = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final Instant NIGHT = Instant.parse("2027-05-31T23:30:00Z");

    @Test
    void everyLineAndTheBalanceAfterIt() {
        Statement statement = new Statement(1_500, List.of(line(Type.GROSS, 100_000, BOOKING, null, null, null),
                line(Type.COMMISSION, -15_000, BOOKING, 15, null, null), line(Type.PAYOUT, -86_499, null, null, "=cmd|' /C calc'!A0", "8831")));
        assertThat(StatementWriter.write(statement, "fr")).isEqualTo("""
                \uFEFF"Date";"Opération";"Date de la sortie";"Réservation";"Note";"Montant (TND)";"Solde (TND)"
                ;"Solde au début de la période";;;;;1,500
                2027-06-01;"Prix de la réservation";2027-06-01;%1$s;;100,000;101,500
                2027-06-01;"Commission 15 %%";2027-06-01;%1$s;;-15,000;86,500
                2027-06-01;"Virement …8831";;;"'=cmd|' /C calc'!A0";-86,499;0,001
                ;"Solde à la fin de la période";;;;;0,001
                """.formatted(BOOKING).replace("\n", "\r\n"));
    }

    @Test
    void everyLanguageHasItsTexts() {
        for (String language : StatementWriter.LANGUAGES) {
            for (Type type : Type.values()) {
                assertThat(StatementWriter.write(new Statement(0, List.of(line(type, -5, null, null, null, null))), language)).contains("-0");
            }
        }
        assertThat(StatementWriter.write(new Statement(0, List.of()), "ar")).contains("الرصيد", "0.000");
    }

    @Test
    void aNoteNeverBreaksTheTableOrRuns() {
        assertThat(StatementWriter.quoted("a;\"b\"\r\nc")).isEqualTo("\"a;\"\"b\"\" c\"");
        for (String start : new String[]{"=", "+", "-", "@", "\t"}) {
            assertThat(StatementWriter.quoted(start + "1")).startsWith("\"'");
        }
    }

    private static LedgerEntry line(Type type, long amount, UUID booking, Integer percent, String note, String digits) {
        return new LedgerEntry(UUID.randomUUID(), UUID.randomUUID(), type, amount, "TND", booking, null, booking == null ? null : NIGHT, percent,
                note, digits, NIGHT, false);
    }
}
