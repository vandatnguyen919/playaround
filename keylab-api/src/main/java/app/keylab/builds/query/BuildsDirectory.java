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

    BuildsDirectory(MyBuilds builds) {
        this.builds = builds;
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

    static BuildSummary summary(BuildRow r) {
        return new BuildSummary(r.id(), r.ownerId(), r.name(), r.visibility(), r.likeCount(), r.copiedFrom(),
                r.version(), r.createdAt(), r.updatedAt(), r.layout(), r.switchSlug(), r.variant(),
                r.mods().stream().map((m) -> new BuildSummary.Mod(m.slug(), m.level())).toList(), r.keycapSet(),
                r.keycapProfile(), r.keycapMaterial(), r.caseMaterial(), r.caseColor(), r.plate(), r.mount(),
                r.deskPad());
    }
}
