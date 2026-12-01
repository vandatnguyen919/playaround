package app.keylab.community.adapter.out.builds;

import java.util.List;
import java.util.UUID;

import app.keylab.builds.BuildsApi;
import app.keylab.community.domain.LikeableBuilds;

import org.springframework.stereotype.Component;

/** {@link LikeableBuilds} through {@link BuildsApi}. */
@Component
class BuildsLikeableBuilds implements LikeableBuilds {

    private final BuildsApi builds;

    BuildsLikeableBuilds(BuildsApi builds) {
        this.builds = builds;
    }

    @Override
    public boolean visibleTo(UUID member, UUID build) {
        return !builds.visible(List.of(build), member).isEmpty();
    }

    @Override
    public void likeCountIs(UUID build, int count) {
        builds.setLikeCount(build, count);
    }
}
