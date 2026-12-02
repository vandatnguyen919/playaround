package app.keylab.community.domain;

/**
 * Which profile tabs visitors see (US-26). The owner always sees every tab.
 * A hidden tab's endpoint answers visitors 403 {@code tab_private}.
 */
public record PublicTabs(boolean builds, boolean liked, boolean collections, boolean activity) {

    public static final PublicTabs ALL = new PublicTabs(true, true, true, true);

    public boolean shows(Tab tab) {
        return switch (tab) {
            case BUILDS -> builds;
            case LIKED -> liked;
            case COLLECTIONS -> collections;
            case ACTIVITY -> activity;
        };
    }

    public enum Tab {
        BUILDS, LIKED, COLLECTIONS, ACTIVITY
    }
}
