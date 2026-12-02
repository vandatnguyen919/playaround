package app.keylab.community.domain;

import java.util.UUID;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Outbound port: the builds a member may like, and where the count goes (US-21). The builds module answers. */
@SecondaryPort
public interface LikeableBuilds {

    /** Whether the member may see the build: a public one, or their own; never a deleted one. */
    boolean visibleTo(UUID member, UUID build);

    /** Hands the build its new like count. */
    void likeCountIs(UUID build, int count);
}
