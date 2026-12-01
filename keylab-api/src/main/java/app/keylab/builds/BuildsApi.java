package app.keylab.builds;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * The direct calls other modules may make into builds (modulith-plan.md:
 * few, explicit, by id). {@code community} pins a daily driver with it
 * (US-26) and shows builds on profiles.
 */
public interface BuildsApi {

    /** Whether the build is the owner's, public and not deleted: the only builds a profile may pin. */
    boolean isPublicBuildOf(UUID owner, UUID buildId);

    /**
     * Builds by id that the viewer may see: public ones, and the viewer's own
     * private ones; never a deleted one. Kept in the order of {@code ids};
     * one the viewer may not see is left out.
     *
     * @param viewer the signed-in caller, or null for a guest
     */
    List<BuildSummary> visible(Collection<UUID> ids, UUID viewer);

    /**
     * An owner's builds that are not deleted, newest first, for a profile's
     * stats, sound signature and badges (US-16): at most {@link #OWNER_LIMIT}.
     *
     * @param includePrivate true for the owner's own view, false for a visitor's
     */
    List<BuildSummary> ofOwner(UUID owner, boolean includePrivate);

    /**
     * One page of an owner's builds that are not deleted, newest first
     * (SOC-02, US-17).
     *
     * @param includePrivate true when the owner asks
     * @throws IllegalArgumentException for a page token that is not from this list
     */
    app.keylab.shared.paging.PageResult<BuildSummary> pageOfOwner(UUID owner, boolean includePrivate,
            app.keylab.shared.paging.PageQuery page);

    /**
     * SOC-11 (US-20): one page of everyone's public builds that are not
     * deleted, leaving out the builds of {@code excludedOwners}.
     *
     * @param popular true for most liked first, false for newest first
     * @throws IllegalArgumentException for a page token that is not from this list
     */
    app.keylab.shared.paging.PageResult<BuildSummary> gallery(boolean popular, Collection<UUID> excludedOwners,
            app.keylab.shared.paging.PageQuery page);

    /** US-21: community counted the build's likes; builds keeps the number for sorting and cards. */
    void setLikeCount(UUID buildId, int count);

    /** How many of an owner's builds {@link #ofOwner} reads at most. */
    int OWNER_LIMIT = 500;
}
