package app.keylab.community.domain;

/**
 * Someone looking at a profile (SOC-01 to SOC-06, US-17). The owner sees
 * everything. A private profile is restricted for everyone else (approved
 * followers arrive with US-18): only its header shows.
 *
 * @param own whether the viewer is the owner
 * @param restricted whether only the header may be shown
 */
public record Visit(Profile profile, boolean own, boolean restricted) {

    public static Visit of(Profile profile, java.util.UUID viewer, boolean privateProfile, boolean approved) {
        boolean own = profile.owner().equals(viewer);
        return new Visit(profile, own, privateProfile && !own && !approved);
    }

    /** Whether the viewer may open this tab: the owner always, others while it is public and the profile not restricted. */
    public boolean mayOpen(PublicTabs.Tab tab) {
        return own || (!restricted && profile.tabs().shows(tab));
    }
}
