package app.keylab.community.application;

import java.util.UUID;

import app.keylab.community.domain.Activities;
import app.keylab.community.domain.BuildNotFound;
import app.keylab.community.domain.LikeableBuilds;
import app.keylab.community.domain.Likes;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * SOC-09 (US-21): like and unlike, both idempotent. A member may like a
 * build they can see; the build's count is recounted on every change, and a
 * first like goes on the member's timeline once.
 */
@PrimaryPort
@Service
public class LikeBuilds {

    private final Likes likes;
    private final LikeableBuilds builds;
    private final Activities activities;

    LikeBuilds(Likes likes, LikeableBuilds builds, Activities activities) {
        this.likes = likes;
        this.builds = builds;
        this.activities = activities;
    }

    /** @throws BuildNotFound when the member may not see the build */
    @Transactional
    public void like(UUID member, UUID build) {
        if (!builds.visibleTo(member, build)) {
            throw new BuildNotFound(build);
        }
        if (likes.add(member, build)) {
            activities.add(member, "liked", "build", build.toString());
            builds.likeCountIs(build, likes.count(build));
        }
    }

    /** Unliking a build that is gone, or never liked, is fine too. */
    @Transactional
    public void unlike(UUID member, UUID build) {
        if (likes.remove(member, build)) {
            builds.likeCountIs(build, likes.count(build));
        }
    }
}
