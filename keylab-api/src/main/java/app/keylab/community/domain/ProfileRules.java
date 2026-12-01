package app.keylab.community.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The field rules of US-24, with the messages of EditProfileDesktop.dc.html.
 * Lengths count characters as the person sees them (code points).
 */
final class ProfileRules {

    static final int NAME_MAX = 40;
    static final int BIO_MAX = 160;
    static final int LOCATION_MAX = 40;
    static final int WEBSITE_MAX = 200;

    private static final Pattern WEBSITE = Pattern.compile("^https?://[^\\s.]+\\.\\S{2,}$");
    private static final Pattern YOUTUBE = Pattern.compile("^[A-Za-z0-9._-]{3,30}$");
    private static final Pattern INSTAGRAM = Pattern.compile("^[A-Za-z0-9._]{1,30}$");
    private static final Pattern DISCORD = Pattern.compile("^[a-z0-9._]{2,32}$");

    private ProfileRules() {
    }

    static List<Violation> check(ProfileFields fields) {
        List<Violation> wrong = new ArrayList<>();
        String name = fields.displayName();
        if (name == null || name.isBlank()) {
            wrong.add(new Violation("/displayName", "required", "Add a display name."));
        }
        else if (length(name) > NAME_MAX) {
            wrong.add(new Violation("/displayName", "too_long", "Use " + NAME_MAX + " characters or fewer."));
        }
        String username = fields.username();
        if (username == null || username.isEmpty()) {
            wrong.add(new Violation("/username", "required", "Pick a username."));
        }
        else {
            Usernames.check(username).ifPresent((why) -> wrong.add(switch (why) {
                case INVALID -> new Violation("/username", "invalid_username",
                        "3–20 characters: lowercase letters, numbers, dots or underscores.");
                // The design shows reserved words as taken. Taken by a member is the use case's
                // question (409), never Usernames.check's answer.
                case RESERVED, TAKEN -> new Violation("/username", "username_reserved",
                        "@" + username + " is taken. Try another.");
            }));
        }
        if (length(fields.bio()) > BIO_MAX) {
            wrong.add(new Violation("/bio", "too_long", "Use " + BIO_MAX + " characters or fewer."));
        }
        if (length(fields.location()) > LOCATION_MAX) {
            wrong.add(new Violation("/location", "too_long", "Use " + LOCATION_MAX + " characters or fewer."));
        }
        Links links = fields.links();
        if (links.website() != null
                && (length(links.website()) > WEBSITE_MAX || !WEBSITE.matcher(links.website()).matches())) {
            wrong.add(new Violation("/links/website", "invalid_url",
                    "Start with https:// and include a domain, like https://you.example."));
        }
        if (links.youtube() != null && !YOUTUBE.matcher(links.youtube()).matches()) {
            wrong.add(new Violation("/links/youtube", "invalid_handle",
                    "Use only your handle, without spaces or the @."));
        }
        if (links.instagram() != null && !INSTAGRAM.matcher(links.instagram()).matches()) {
            wrong.add(new Violation("/links/instagram", "invalid_handle",
                    "Use letters, numbers, dots and underscores."));
        }
        if (links.discord() != null && !DISCORD.matcher(links.discord()).matches()) {
            wrong.add(new Violation("/links/discord", "invalid_handle",
                    "2–32 lowercase letters, numbers, dots or underscores."));
        }
        return wrong;
    }

    private static int length(String text) {
        return text == null ? 0 : text.codePointCount(0, text.length());
    }
}
