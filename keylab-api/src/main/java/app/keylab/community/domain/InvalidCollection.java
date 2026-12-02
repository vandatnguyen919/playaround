package app.keylab.community.domain;

import java.util.List;

/** One or more collection fields, or the item to add, break a rule (422). */
public final class InvalidCollection extends CommunityException {

    private final List<Violation> violations;

    public InvalidCollection(List<Violation> violations) {
        super("The collection breaks " + violations.size() + " rule(s)");
        this.violations = List.copyOf(violations);
    }

    public List<Violation> violations() {
        return violations;
    }
}
