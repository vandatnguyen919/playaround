package app.keylab.community.domain;

/** No one has this username (SOC-07). */
public class UserNotFound extends CommunityException {

    private final String username;

    public UserNotFound(String username) {
        super("No one is @" + username);
        this.username = username;
    }

    public String username() {
        return username;
    }
}
