package io.github.anmolpurwar.flakyradar.api.web;

import io.github.anmolpurwar.flakyradar.api.ingest.InvalidPayloadException;
import io.github.anmolpurwar.flakyradar.api.ingest.PayloadTooLargeException;
import io.github.anmolpurwar.flakyradar.api.ingest.RunConflictException;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps domain exceptions to RFC 9457 {@code application/problem+json} responses (docs/api-contract.md §2). */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final String PROBLEM_BASE = "https://flakyradar.dev/problems/";

    @ExceptionHandler(InvalidPayloadException.class)
    ProblemDetail invalid(InvalidPayloadException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                e.problems().size() + (e.problems().size() == 1 ? " field is" : " fields are") + " invalid");
        problem.setType(URI.create(PROBLEM_BASE + "validation"));
        problem.setTitle("Invalid run payload");
        problem.setProperty("errors", e.problems());
        return problem;
    }

    @ExceptionHandler(RunConflictException.class)
    ProblemDetail conflict(RunConflictException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
        problem.setType(URI.create(PROBLEM_BASE + "run-conflict"));
        problem.setTitle("Run already exists with a different payload");
        return problem;
    }

    @ExceptionHandler(PayloadTooLargeException.class)
    ProblemDetail tooLarge(PayloadTooLargeException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONTENT_TOO_LARGE, e.getMessage());
        problem.setTitle("Payload Too Large");
        return problem;
    }
}
