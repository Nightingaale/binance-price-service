package com.example.binancepriceservice.controller;

import com.example.binancepriceservice.service.exception.DatabaseUnavailableException;
import com.example.binancepriceservice.service.exception.InsufficientTrendDataException;
import com.example.binancepriceservice.service.exception.PriceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleInvalidParameters() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Expected from <= to, page >= 0 and size > 0.");
    }

    @ExceptionHandler(PriceNotFoundException.class)
    public ProblemDetail handlePriceNotFound(PriceNotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(InsufficientTrendDataException.class)
    public ProblemDetail handleInsufficientTrendData(InsufficientTrendDataException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage());
    }

    @ExceptionHandler(DatabaseUnavailableException.class)
    public ProblemDetail handleDatabaseUnavailable(DatabaseUnavailableException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
        problem.setProperty("code", "DATABASE_UNAVAILABLE");
        return problem;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpectedError(Exception exception) {
        log.error("Unexpected error while processing the request", exception);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected error occurred while processing the request.");
    }
}
