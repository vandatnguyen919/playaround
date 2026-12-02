package app.keylab.community.application;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import app.keylab.community.domain.Blocks;
import app.keylab.community.domain.Follows;
import app.keylab.community.domain.Profile;
import app.keylab.community.domain.Profiles;
import app.keylab.community.domain.Visit;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** US-17: profiles as other people see them (SOC-01 to SOC-06), and UserRefs for lists. */
@PrimaryPort
@Service
public class ViewProfiles {

    private final Profiles profiles;
    private final Follows follows;
    private final Blocks blocks;

    ViewProfiles(Profiles profiles, Follows follows, Blocks blocks) {
        this.profiles = profiles;
        this.follows = follows;
        this.blocks = blocks;
    }

    /** Whether the viewer blocked the owner (US-23), so the profile offers Unblock. */
    @Transactional(readOnly = true)
    public boolean blocked(UUID viewer, UUID owner) {
        return blocks.has(viewer, owner);
    }

    /** The viewer's follow of the owner, if any (US-18). */
    @Transactional(readOnly = true)
    public Optional<Follows.Status> follow(UUID viewer, UUID owner) {
        return follows.of(viewer, owner);
    }

    /**
     * @param viewer the signed-in caller, or null for a guest
     * An approved (active) follower sees a private profile as anyone sees a public one (US-18).
     *
     * @return empty when no one has this username, or its owner blocked the viewer (US-23)
     */
    @Transactional(readOnly = true)
    public Optional<Visit> visit(String username, UUID viewer) {
        return profiles.byUsername(username)
            .filter((profile) -> !blocks.has(profile.owner(), viewer))
            .map((profile) -> Visit.of(profile, viewer, profiles.isPrivate(profile.owner()),
                    follows.of(viewer, profile.owner()).filter((s) -> s == Follows.Status.ACTIVE).isPresent()));
    }

    /** Whether the owner lets visitors try their setup (US-19). */
    @Transactional(readOnly = true)
    public boolean allowsTrySetup(UUID owner) {
        return profiles.allowsTrySetup(owner);
    }

    @Transactional(readOnly = true)
    public List<Profile> owners(Collection<UUID> owners) {
        return profiles.byOwners(owners);
    }

    @Transactional(readOnly = true)
    public Optional<Profile> owner(UUID owner) {
        return profiles.load(owner);
    }
}
