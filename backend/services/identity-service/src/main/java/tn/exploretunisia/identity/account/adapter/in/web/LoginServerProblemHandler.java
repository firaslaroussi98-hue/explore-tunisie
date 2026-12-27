package tn.exploretunisia.identity.account.adapter.in.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tn.exploretunisia.commons.error.ApiExceptionHandler;
import tn.exploretunisia.commons.error.Problems;
import tn.exploretunisia.identity.account.application.LoginServerUnavailableException;
import tn.exploretunisia.identity.account.application.Obligations;

@RestControllerAdvice
@Order(ApiExceptionHandler.ORDER - 1)
class LoginServerProblemHandler {

    private static final Logger log = LoggerFactory.getLogger(LoginServerProblemHandler.class);

    @ExceptionHandler
    ProblemDetail notAnswered(Obligations.UnavailableException ex) {
        log.error("Bookings or payments could not be checked: {}", ex.getCause().getClass().getName());
        return Problems.of(HttpStatus.SERVICE_UNAVAILABLE, "CHECK_UNAVAILABLE",
                "Open bookings and payments could not be checked, so nothing was changed; please retry later");
    }

    @ExceptionHandler
    ProblemDetail unavailable(LoginServerUnavailableException ex) {
        // Only its class: the message can contain the question, and with it an address.
        log.error("The login server failed: {}", ex.getCause().getClass().getName());
        return Problems.of(HttpStatus.SERVICE_UNAVAILABLE, "LOGIN_SERVER_UNAVAILABLE",
                "Accounts are temporarily unavailable; please retry later");
    }
}
