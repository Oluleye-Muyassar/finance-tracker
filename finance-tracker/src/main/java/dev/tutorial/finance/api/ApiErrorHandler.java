package dev.tutorial.finance.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiErrorHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)

    ProblemDetail validation(MethodArgumentNotValidException invalid) {

        var problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setTitle("Invalid request");

        problem.setDetail("Check the submitted fields and try again.");
        return problem;
    }

    @ExceptionHandler(ResponseStatusException.class)

    ProblemDetail status(ResponseStatusException failure) {
        var problem = ProblemDetail.forStatus(failure.getStatusCode());
        if (failure.getStatusCode() instanceof HttpStatus known) {
            problem.setTitle(known.getReasonPhrase());
        }
        problem.setDetail(failure.getReason());
        return problem;
    }
}
