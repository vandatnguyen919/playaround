package app.keylab.community.query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import app.keylab.builds.BuildSummary;
import app.keylab.builds.BuildsApi;

import org.springframework.stereotype.Component;

/**
 * Builds as profiles show them, read through {@link BuildsApi}. The daily
 * driver shows only while it is public: a pin to a build that went private or
 * was deleted reads as none, even before community has heard of it (US-26).
 */
@Component
public class ProfileBuilds {

    private final BuildsApi builds;

    ProfileBuilds(BuildsApi builds) {
        this.builds = builds;
    }

    /** SOC-02: one page of an owner's builds, private ones only for the owner. */
    public app.keylab.shared.paging.PageResult<BuildSummary> page(UUID owner, boolean own,
            app.keylab.shared.paging.PageQuery page) {
        return builds.pageOfOwner(owner, own, page);
    }

    /** Builds by id the viewer may see, in the order asked. */
    public List<BuildSummary> visible(java.util.Collection<UUID> ids, UUID viewer) {
        return builds.visible(ids, viewer);
    }

    /** The pinned build, while it is the owner's, public and not deleted. */
    public Optional<BuildSummary> dailyDriver(UUID owner, UUID pin) {
        if (pin == null) {
            return Optional.empty();
        }
        return builds.visible(List.of(pin), null).stream()
            .filter((build) -> build.ownerId().equals(owner))
            .findFirst();
    }
}
