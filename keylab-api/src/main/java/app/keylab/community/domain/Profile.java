package app.keylab.community.domain;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * A member's profile (US-24): the header other people see and the links,
 * the pinned daily driver and which tabs visitors see (US-26). Only its owner
 * changes it. The row version is the ETag.
 */
public final class Profile {

    public static final String DEFAULT_AVATAR_COLOR = "#FFD24D";

    /** The colours behind the initials (EditProfileDesktop): sun, lime, sky, coral, cream. */
    public static final List<String> AVATAR_COLORS = List.of("#FFD24D", "#C6F079", "#99D6FF", "#F16B53", "#FFFDF5");

    private final UUID owner;
    private ProfileFields fields;
    private UUID dailyDriver;
    private PublicTabs tabs;
    private String avatarColor;
    private final Avatar avatar;
    private final Instant joinedAt;
    private final long version;
    private boolean changed;

    public Profile(UUID owner, ProfileFields fields, String avatarColor, Instant joinedAt, long version) {
        this(owner, fields, null, PublicTabs.ALL, avatarColor, null, joinedAt, version);
    }

    public Profile(UUID owner, ProfileFields fields, UUID dailyDriver, PublicTabs tabs, String avatarColor,
            Avatar avatar, Instant joinedAt, long version) {
        this.owner = Objects.requireNonNull(owner);
        this.fields = Objects.requireNonNull(fields);
        this.dailyDriver = dailyDriver;
        this.tabs = tabs == null ? PublicTabs.ALL : tabs;
        this.avatarColor = avatarColor;
        this.avatar = avatar;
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
        edit(new ProfileEdit(wanted, dailyDriver, tabs, avatarColor), (build) -> true);
    }

    /**
     * Replaces everything ME-02 edits. A new pin must name one of the
     * owner's public builds (US-26); keeping the current pin is not checked
     * again.
     *
     * @param pinnable whether a build may be pinned: the owner's, public, not deleted
     * @throws InvalidProfile naming every field that breaks a rule; nothing changes then
     */
    public void edit(ProfileEdit wanted, Predicate<UUID> pinnable) {
        ProfileFields clean = clean(wanted.fields());
        List<Violation> wrong = new java.util.ArrayList<>(ProfileRules.check(clean));
        UUID pin = wanted.dailyDriver();
        if (pin != null && !pin.equals(dailyDriver) && !pinnable.test(pin)) {
            wrong.add(new Violation("/dailyDriverBuildId", "build_not_pinnable",
                    "Only your public builds can be pinned. Make it public in My builds first."));
        }
        String color = wanted.avatarColor() == null ? avatarColor : wanted.avatarColor().toUpperCase(Locale.ROOT);
        if (!AVATAR_COLORS.contains(color) && !color.equals(avatarColor)) {
            wrong.add(new Violation("/avatarColor", "invalid_color", "Pick one of the five colours."));
        }
        if (!wrong.isEmpty()) {
            throw new InvalidProfile(wrong);
        }
        if (!clean.equals(fields) || !Objects.equals(pin, dailyDriver) || !wanted.tabs().equals(tabs)
                || !color.equals(avatarColor)) {
            fields = clean;
            dailyDriver = pin;
            tabs = wanted.tabs();
            avatarColor = color;
            changed = true;
        }
    }

    /** What ME-02 edits, as it is now: the target a patch applies to. */
    public ProfileEdit editable() {
        return new ProfileEdit(fields, dailyDriver, tabs, avatarColor);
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

    /** The pinned build, or null. It may have gone private since; readers check. */
    public UUID dailyDriver() {
        return dailyDriver;
    }

    public PublicTabs tabs() {
        return tabs;
    }

    /** The uploaded avatar, or null for initials on {@link #avatarColor()}. */
    public Avatar avatar() {
        return avatar;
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
