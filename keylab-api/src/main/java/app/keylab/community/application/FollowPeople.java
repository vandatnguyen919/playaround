package app.keylab.community.application;

import java.util.UUID;

import app.keylab.community.domain.Activities;
import app.keylab.community.domain.CannotFollowSelf;
import app.keylab.community.domain.Blocks;
import app.keylab.community.domain.Follows;
import app.keylab.community.domain.Follows.Status;
import app.keylab.community.domain.Profile;
import app.keylab.community.domain.Profiles;
import app.keylab.community.domain.UserNotFound;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * US-18, SOC-07: follow and unfollow, both idempotent. Following a private
 * profile is a request until its owner approves it; a new active follow
 * goes on the follower's timeline.
 */
@PrimaryPort
@Service
public class FollowPeople {

    private final Profiles profiles;
    private final Follows follows;
    private final Activities activities;
    private final OpenProfile openProfile;
    private final Blocks blocks;

    FollowPeople(Profiles profiles, Follows follows, Activities activities, OpenProfile openProfile, Blocks blocks) {
        this.blocks = blocks;
        this.profiles = profiles;
        this.follows = follows;
        this.activities = activities;
        this.openProfile = openProfile;
    }

    /**
     * @param name the caller's Keycloak name, to start their profile if they have none yet
     * @return the follow as it now stands
     * @throws UserNotFound when no one has the username
     * @throws CannotFollowSelf when it is the caller's own
     */
    @Transactional
    public Status follow(UUID member, String name, String keycloakUsername, String username) {
        Profile target = profiles.byUsername(username)
            .filter((p) -> !blocks.has(p.owner(), member))
            .orElseThrow(() -> new UserNotFound(username));
        if (target.owner().equals(member)) {
            throw new CannotFollowSelf();
        }
        // A follower is someone others can see in a list: make sure they have a profile.
        openProfile.of(member, name, keycloakUsername);
        Status wanted = profiles.isPrivate(target.owner()) ? Status.REQUESTED : Status.ACTIVE;
        if (follows.addIfAbsent(member, target.owner(), wanted) && wanted == Status.ACTIVE) {
            activities.add(member, "followed", "user", target.owner().toString());
        }
        return follows.of(member, target.owner()).orElse(wanted);
    }

    /** @throws UserNotFound when no one has the username */
    @Transactional
    public void unfollow(UUID member, String username) {
        Profile target = profiles.byUsername(username).orElseThrow(() -> new UserNotFound(username));
        follows.remove(member, target.owner());
    }
}
