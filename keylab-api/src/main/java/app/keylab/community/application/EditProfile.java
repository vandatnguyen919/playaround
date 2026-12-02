package app.keylab.community.application;

import java.util.UUID;
import java.util.function.LongConsumer;
import java.util.function.UnaryOperator;

import app.keylab.community.domain.Profile;
import app.keylab.community.domain.PinnableBuilds;
import app.keylab.community.domain.ProfileEdit;
import app.keylab.community.domain.Profiles;
import app.keylab.community.domain.UsernameTaken;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * ME-02 (US-24, US-26): the member edits their name, username, bio, location,
 * links, daily driver and public tabs. The caller brings the precondition check and the patch as functions,
 * because both are about the request (If-Match, JSON Merge Patch). They run
 * in the order the API answers: the precondition (412), the field rules
 * (422), then whether the username is free (409).
 */
@PrimaryPort
@Service
public class EditProfile {

    private final OpenProfile openProfile;
    private final Profiles profiles;
    private final PinnableBuilds pinnable;

    EditProfile(OpenProfile openProfile, Profiles profiles, PinnableBuilds pinnable) {
        this.openProfile = openProfile;
        this.profiles = profiles;
        this.pinnable = pinnable;
    }

    @Transactional
    public Profile edit(UUID member, String name, String keycloakUsername, LongConsumer versionCheck,
            UnaryOperator<ProfileEdit> patch) {
        Profile profile = openProfile.of(member, name, keycloakUsername);
        versionCheck.accept(profile.version());
        profile.edit(patch.apply(profile.editable()), (build) -> pinnable.isPublicBuildOf(member, build));
        if (!profile.changed()) {
            return profile;
        }
        String username = profile.fields().username();
        if (profiles.isTaken(username, member)) {
            throw new UsernameTaken(username);
        }
        profiles.save(profile);
        return profiles.load(member).orElseThrow();
    }
}
