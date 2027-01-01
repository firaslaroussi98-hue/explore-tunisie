package tn.exploretunisia.assistant.adapter.in.web;

import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tn.exploretunisia.assistant.application.AssistantUnavailableException;
import tn.exploretunisia.commons.error.ApiExceptionHandler;
import tn.exploretunisia.commons.error.Problems;

@RestControllerAdvice
@Order(ApiExceptionHandler.ORDER - 1)
class AssistantProblemHandler {

    @ExceptionHandler
    ProblemDetail unavailable(AssistantUnavailableException ex) {
        return Problems.of(HttpStatus.SERVICE_UNAVAILABLE, ex.code(), "The assistant cannot answer now; the search works as always");
    }
}
