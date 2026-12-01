package app.keylab.community.domain;

/** Another member already has this username (409 username_taken). */
public final class UsernameTaken extends CommunityException {

    private final String username;

    public UsernameTaken(String username) {
        super("The username is taken");
        this.username = username;
    }

    public String username() {
        return username;
    }
}
