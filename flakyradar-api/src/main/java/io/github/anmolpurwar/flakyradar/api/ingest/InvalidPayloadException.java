package io.github.anmolpurwar.flakyradar.api.ingest;

import java.util.List;

/** The request body is malformed or breaks a rule → 400 with every problem listed. */
public class InvalidPayloadException extends RuntimeException {

    public record FieldProblem(String field, String message) {
    }

    private final transient List<FieldProblem> problems;

    public InvalidPayloadException(List<FieldProblem> problems) {
        super(problems.size() + " invalid field(s)");
        this.problems = List.copyOf(problems);
    }

    public List<FieldProblem> problems() {
        return problems;
    }
}
