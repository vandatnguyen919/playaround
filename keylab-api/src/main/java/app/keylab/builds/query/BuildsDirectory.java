package app.keylab.builds.query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import app.keylab.builds.BuildSummary;
import app.keylab.builds.BuildsApi;

import org.springframework.stereotype.Component;

/** {@link BuildsApi}: reads only, straight from the read side. */
@Component
class BuildsDirectory implements BuildsApi {

    private final MyBuilds builds;
    private final app.keylab.builds.application.CountLikes likes;

    BuildsDirectory(MyBuilds builds, app.keylab.builds.application.CountLikes likes) {
        this.builds = builds;
        this.likes = likes;
    }

    @Override
    public void setLikeCount(UUID buildId, int count) {
        likes.set(buildId, count);
    }

    @Override
    public boolean isPublicBuildOf(UUID owner, UUID buildId) {
        return builds.isPublicBuildOf(owner, buildId);
    }

    @Override
    public List<BuildSummary> visible(Collection<UUID> ids, UUID viewer) {
        return builds.visible(ids, viewer).stream().map(BuildsDirectory::summary).toList();
    }

    @Override
    public List<BuildSummary> ofOwner(UUID owner, boolean includePrivate) {
        return builds.ofOwner(owner, includePrivate, OWNER_LIMIT).stream().map(BuildsDirectory::summary).toList();
    }

    @Override
    public app.keylab.shared.paging.PageResult<BuildSummary> pageOfOwner(UUID owner, boolean includePrivate,
            app.keylab.shared.paging.PageQuery page) {
        try {
            return builds.list(owner, includePrivate ? null : "public", MyBuilds.Sort.CREATED, page)
                .map(BuildsDirectory::summary);
        }
        catch (MyBuilds.BadPageToken ex) {
            throw new IllegalArgumentException("page_token is not from this list", ex);
        }
    }

    @Override
    public app.keylab.shared.paging.PageResult<BuildSummary> gallery(boolean popular,
            Collection<UUID> excludedOwners, app.keylab.shared.paging.PageQuery page) {
        try {
            return builds.gallery(popular, excludedOwners, page).map(BuildsDirectory::summary);
        }
        catch (MyBuilds.BadPageToken ex) {
            throw new IllegalArgumentException("page_token is not from this list", ex);
        }
    }

    static BuildSummary summary(BuildRow r) {
        return new BuildSummary(r.id(), r.ownerId(), r.name(), r.visibility(), r.likeCount(), r.copiedFrom(),
                r.version(), r.createdAt(), r.updatedAt(), r.layout(), r.switchSlug(), r.variant(),
                r.mods().stream().map((m) -> new BuildSummary.Mod(m.slug(), m.level())).toList(), r.keycapSet(),
                r.keycapProfile(), r.keycapMaterial(), r.caseMaterial(), r.caseColor(), r.plate(), r.mount(),
                r.deskPad());
    }
}
