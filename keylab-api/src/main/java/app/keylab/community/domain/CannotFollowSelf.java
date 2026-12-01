package app.keylab.community.domain;

/** A member tried to follow themselves (SOC-07). */
public class CannotFollowSelf extends CommunityException {

    public CannotFollowSelf() {
        super("You cannot follow yourself");
    }
}
