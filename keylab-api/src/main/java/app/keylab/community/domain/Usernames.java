package app.keylab.community.domain;

import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The username rule (ME-02, ME-03): 3 to 20 of {@code a-z 0-9 . _}, and not a
 * word KeyLab keeps for itself. Whether another member has it is a question
 * for {@link Profiles}.
 */
public final class Usernames {

    static final Pattern SHAPE = Pattern.compile("^[a-z0-9._]{3,20}$");

    /** Words that would look official or clash with app paths. */
    static final Set<String> RESERVED = Set.of("keylab", "admin", "administrator", "support", "help", "api",
            "me", "settings", "profile", "moderator", "mod", "staff", "team", "root", "system", "official");

    private Usernames() {
    }

    /** Why this username cannot be used by anyone, or empty when its shape is fine and it is not reserved. */
    public static Optional<UsernameProblem> check(String username) {
        if (username == null || !SHAPE.matcher(username).matches()) {
            return Optional.of(UsernameProblem.INVALID);
        }
        if (RESERVED.contains(username)) {
            return Optional.of(UsernameProblem.RESERVED);
        }
        return Optional.empty();
    }

    /**
     * A first username from what Keycloak knows (its username or the email):
     * lowercased, the part before an {@code @}, other characters dropped,
     * padded or cut to fit. Not checked against other members.
     */
    public static String suggest(String keycloakUsername) {
        String base = keycloakUsername == null ? "" : keycloakUsername.toLowerCase(java.util.Locale.ROOT);
        int at = base.indexOf('@');
        if (at >= 0) {
            base = base.substring(0, at);
        }
        base = base.replaceAll("[^a-z0-9._]", "");
        if (base.length() > 20) {
            base = base.substring(0, 20);
        }
        if (base.length() < 3 || RESERVED.contains(base)) {
            base = (base + "member").substring(0, Math.min(20, base.length() + 6));
        }
        return base;
    }

    /** {@code suggestion} with a number on the end, still at most 20 characters. */
    public static String withNumber(String suggestion, int number) {
        String suffix = Integer.toString(number);
        String head = suggestion.length() + suffix.length() > 20 ? suggestion.substring(0, 20 - suffix.length())
                : suggestion;
        return head + suffix;
    }
}
