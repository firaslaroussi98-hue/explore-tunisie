package tn.exploretunisia.identity.provider.adapter.in.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tn.exploretunisia.commons.error.ApiExceptionHandler;
import tn.exploretunisia.commons.error.Problems;
import tn.exploretunisia.identity.provider.application.StorageUnavailableException;

@RestControllerAdvice
@Order(ApiExceptionHandler.ORDER - 1)
class StorageProblemHandler {

    private static final Logger log = LoggerFactory.getLogger(StorageProblemHandler.class);

    @ExceptionHandler
    ProblemDetail unavailable(StorageUnavailableException ex) {
        log.error("Document storage failed", ex);
        return Problems.of(HttpStatus.SERVICE_UNAVAILABLE, "STORAGE_UNAVAILABLE",
                "Documents are temporarily unavailable; please retry later");
    }
}
