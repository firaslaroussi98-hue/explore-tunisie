package tn.exploretunisia.commons.history;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.web.PageResponse;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/** For SUPER_ADMIN only, see ServiceSecurityAutoConfiguration. Each service answers for itself. */
@RestController
@RequestMapping("/api/v1/admin/history/${spring.application.name}")
@Tag(name = "History (super administrator)")
public class HistoryController {

    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");

    private final HistoryLog history;

    public HistoryController(HistoryLog history) {
        this.history = history;
    }

    @GetMapping
    @Operation(summary = "Earlier versions of the records of this service, newest first; both dates are included, in Tunisian time")
    public PageResponse<HistoryLog.Version> find(@RequestParam(required = false) String table,
                                                 @RequestParam(required = false) String record,
                                                 @RequestParam(required = false) UUID actor,
                                                 @RequestParam(required = false) LocalDate from,
                                                 @RequestParam(required = false) LocalDate to,
                                                 @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                                                 @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return history.find(new HistoryLog.Filter(blankToNull(table), blankToNull(record), actor,
                from == null ? null : from.atStartOfDay(TUNIS).toInstant(),
                to == null ? null : to.plusDays(1).atStartOfDay(TUNIS).toInstant()), page, size);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
