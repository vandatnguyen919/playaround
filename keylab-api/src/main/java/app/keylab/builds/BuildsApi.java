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
}
