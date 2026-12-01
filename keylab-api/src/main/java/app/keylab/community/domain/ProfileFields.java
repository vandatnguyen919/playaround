package app.keylab.community.domain;

/**
 * What a member edits on the Edit profile page in US-24: name, username, bio,
 * location and links. Bio and location are empty text when not set.
 */
public record ProfileFields(String displayName, String username, String bio, String location, Links links) {

    public ProfileFields {
        bio = bio == null ? "" : bio;
        location = location == null ? "" : location;
        links = links == null ? Links.NONE : links;
    }
}
