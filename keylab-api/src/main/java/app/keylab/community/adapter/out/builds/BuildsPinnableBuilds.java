package app.keylab.community.adapter.out.builds;

import java.util.UUID;

import app.keylab.builds.BuildsApi;
import app.keylab.community.domain.PinnableBuilds;

import org.springframework.stereotype.Component;

/** {@link PinnableBuilds} through {@link BuildsApi}. */
@Component
class BuildsPinnableBuilds implements PinnableBuilds {

    private final BuildsApi builds;

    BuildsPinnableBuilds(BuildsApi builds) {
        this.builds = builds;
    }

    @Override
    public boolean isPublicBuildOf(UUID owner, UUID buildId) {
        return builds.isPublicBuildOf(owner, buildId);
    }
}
