package app.keylab.community.domain;

import java.util.List;

/** One or more profile fields break a rule (422). */
public final class InvalidProfile extends CommunityException {

    private final List<Violation> violations;

    public InvalidProfile(List<Violation> violations) {
        super("The profile breaks " + violations.size() + " rule(s)");
        this.violations = List.copyOf(violations);
    }

    public List<Violation> violations() {
        return violations;
    }
}
