package app.keylab.community.domain;

/** The profile moved past the version this change was based on (412). */
public final class ProfileChangedMeanwhile extends CommunityException {

    public ProfileChangedMeanwhile() {
        super("The profile changed since it was loaded");
    }
}
