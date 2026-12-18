package io.github.anmolpurwar.flakyradar.api.ingest;

import io.github.anmolpurwar.flakyradar.api.ingest.InvalidPayloadException.FieldProblem;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Raw bytes → validated {@link IngestRequest}, or an {@link InvalidPayloadException} listing EVERY problem (so a
 * client developer fixes them all in one go, not one per request).
 *
 * <p>We parse ourselves (instead of {@code @RequestBody IngestRequest}) because the idempotency hash needs the exact
 * raw bytes the client sent.
 */
@Component
public class PayloadReader {

    private final JsonMapper jsonMapper;
    private final Validator validator;

    public PayloadReader(JsonMapper jsonMapper, Validator validator) {
        this.jsonMapper = jsonMapper;
        this.validator = validator;
    }

    public IngestRequest read(byte[] body) {
        IngestRequest request;
        try {
            request = jsonMapper.readValue(body, IngestRequest.class);
        } catch (JacksonException e) {
            throw new InvalidPayloadException(List.of(new FieldProblem("body", "not valid JSON for a run: "
                    + e.getOriginalMessage())));
        }
        if (request == null) {
            throw new InvalidPayloadException(List.of(new FieldProblem("body", "must not be empty")));
        }

        List<FieldProblem> problems = new ArrayList<>();
        for (ConstraintViolation<IngestRequest> v : validator.validate(request)) {
            problems.add(new FieldProblem(v.getPropertyPath().toString(), v.getMessage()));
        }
        problems.addAll(crossFieldProblems(request));
        if (!problems.isEmpty()) {
            problems.sort(Comparator.comparing(FieldProblem::field));
            throw new InvalidPayloadException(problems);
        }
        return request;
    }

    /** Rules that involve more than one field, which annotations can't express. */
    private static List<FieldProblem> crossFieldProblems(IngestRequest r) {
        List<FieldProblem> problems = new ArrayList<>();
        if (r.startedAt() != null && r.finishedAt() != null && r.finishedAt().isBefore(r.startedAt())) {
            problems.add(new FieldProblem("finishedAt", "must not be before startedAt"));
        }
        if (r.executions() == null) {
            return problems;
        }
        Set<List<Object>> seen = new HashSet<>();
        for (int i = 0; i < r.executions().size(); i++) {
            IngestRequest.Execution e = r.executions().get(i);
            if (e == null) {
                continue;
            }
            if ("FAILED".equals(e.status()) && (e.exceptionType() == null || e.exceptionType().isBlank())) {
                problems.add(new FieldProblem("executions[" + i + "].exceptionType", "is required when status is FAILED"));
            }
            List<Object> identity = List.of(String.valueOf(e.className()), String.valueOf(e.methodName()),
                    e.parametersOrEmpty(), String.valueOf(e.attemptNumber()));
            if (!seen.add(identity)) {
                problems.add(new FieldProblem("executions[" + i + "]",
                        "duplicate attempt: same test, parameters and attemptNumber appear twice"));
            }
        }
        return problems;
    }
}
