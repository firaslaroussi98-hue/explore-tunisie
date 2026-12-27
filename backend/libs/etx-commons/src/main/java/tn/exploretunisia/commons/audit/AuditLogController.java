package tn.exploretunisia.commons.audit;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.web.PageResponse;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/** For ADMIN only, see ServiceSecurityAutoConfiguration. Each service answers for itself. */
@RestController
@RequestMapping("/api/v1/admin/audit-log/${spring.application.name}")
@Tag(name = "Audit log (admin)")
public class AuditLogController {

    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");

    private final AuditLog log;

    public AuditLogController(AuditLog log) {
        this.log = log;
    }

    @GetMapping
    @Operation(summary = "What staff did in this service, newest first; both dates are included, in Tunisian time. "
            + "With the time and id of the last entry that you have, only older ones")
    public PageResponse<AuditLog.Entry> find(@RequestParam(required = false) UUID actor,
                                             @RequestParam(required = false) String action,
                                             @RequestParam(required = false) String target,
                                             @RequestParam(required = false) LocalDate from,
                                             @RequestParam(required = false) LocalDate to,
                                             @RequestParam(required = false) Instant afterTime,
                                             @RequestParam(required = false) UUID afterId,
                                             @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                                             @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return log.find(new AuditLog.Filter(actor, blankToNull(action), blankToNull(target),
                from == null ? null : from.atStartOfDay(TUNIS).toInstant(),
                to == null ? null : to.plusDays(1).atStartOfDay(TUNIS).toInstant(),
                afterTime == null || afterId == null ? null : new AuditLog.Position(afterTime, afterId)), page, size);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
