package app.keylab.community.domain;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * A member's profile (US-24): the header other people see and the links.
 * Only its owner changes it. The row version is the ETag.
 */
public final class Profile {

    public static final String DEFAULT_AVATAR_COLOR = "#FFD24D";

    private final UUID owner;
    private ProfileFields fields;
    private final String avatarColor;
    private final Instant joinedAt;
    private final long version;
    private boolean changed;

    public Profile(UUID owner, ProfileFields fields, String avatarColor, Instant joinedAt, long version) {
        this.owner = Objects.requireNonNull(owner);
        this.fields = Objects.requireNonNull(fields);
        this.avatarColor = avatarColor;
        this.joinedAt = joinedAt;
        this.version = version;
    }

    /** A new member's first profile, before it is stored. The username is assumed free and well formed. */
    public static Profile first(UUID owner, String displayName, String username) {
        String name = displayName == null || displayName.isBlank() ? username : displayName.strip();
        if (name.codePointCount(0, name.length()) > ProfileRules.NAME_MAX) {
            name = name.substring(0, name.offsetByCodePoints(0, ProfileRules.NAME_MAX)).strip();
        }
        return new Profile(owner, new ProfileFields(name, username, "", "", Links.NONE), DEFAULT_AVATAR_COLOR,
                null, 0);
    }

    /**
     * Replaces the editable fields, after trimming them and turning empty
     * links into none.
     *
     * @throws InvalidProfile when a field breaks a rule; nothing changes then
     */
    public void edit(ProfileFields wanted) {
        ProfileFields clean = clean(wanted);
        List<Violation> wrong = ProfileRules.check(clean);
        if (!wrong.isEmpty()) {
            throw new InvalidProfile(wrong);
        }
        if (!clean.equals(fields)) {
            fields = clean;
            changed = true;
        }
    }

    private static ProfileFields clean(ProfileFields wanted) {
        Links l = wanted.links();
        return new ProfileFields(strip(wanted.displayName()), strip(wanted.username()), strip(wanted.bio()),
                strip(wanted.location()),
                new Links(blankToNull(l.website()), blankToNull(l.youtube()), blankToNull(l.instagram()),
                        blankToNull(l.discord())));
    }

    private static String strip(String text) {
        return text == null ? null : text.strip();
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    /** The letters on the avatar square when there is no photo: one per word of the name, at most two. */
    public String initials() {
        StringBuilder letters = new StringBuilder();
        int count = 0;
        for (String word : fields.displayName().strip().split("\\s+")) {
            if (!word.isEmpty() && count < 2) {
                letters.appendCodePoint(word.codePointAt(0));
                count++;
            }
        }
        return letters.isEmpty() ? "?" : letters.toString().toUpperCase(Locale.ROOT);
    }

    public UUID owner() {
        return owner;
    }

    public ProfileFields fields() {
        return fields;
    }

    public String avatarColor() {
        return avatarColor;
    }

    /** When the profile was made; null until it is stored. */
    public Instant joinedAt() {
        return joinedAt;
    }

    public long version() {
        return version;
    }

    /** Whether {@link #edit} changed anything since the profile was loaded. */
    public boolean changed() {
        return changed;
    }
}
