package tn.exploretunisia.commons.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tn.exploretunisia.commons.error.ApiExceptionHandler;
import tn.exploretunisia.commons.error.Problems;

@RestControllerAdvice
@Order(ApiExceptionHandler.ORDER - 1)
class StorageProblemHandler {

    private static final Logger log = LoggerFactory.getLogger(StorageProblemHandler.class);

    @ExceptionHandler
    ProblemDetail notScanned(ScannerUnavailableException ex) {
        log.error("A file could not be scanned", ex);
        return Problems.of(HttpStatus.SERVICE_UNAVAILABLE, "SCANNER_UNAVAILABLE", "The file cannot be checked now; please retry later");
    }

    @ExceptionHandler
    ProblemDetail unavailable(StorageUnavailableException ex) {
        log.error("The file storage failed", ex);
        return Problems.of(HttpStatus.SERVICE_UNAVAILABLE, "STORAGE_UNAVAILABLE",
                "Files are temporarily unavailable; please retry later");
    }
}
