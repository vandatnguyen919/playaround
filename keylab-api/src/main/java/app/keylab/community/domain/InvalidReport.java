package app.keylab.community.domain;

import java.util.List;

/** A report names a reason or note that breaks a rule (422, SOC-12). */
public final class InvalidReport extends CommunityException {

    private final List<Violation> violations;

    public InvalidReport(List<Violation> violations) {
        super("The report breaks " + violations.size() + " rule(s)");
        this.violations = List.copyOf(violations);
    }

    public List<Violation> violations() {
        return violations;
    }
}
