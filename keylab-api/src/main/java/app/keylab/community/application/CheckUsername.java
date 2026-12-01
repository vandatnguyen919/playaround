package app.keylab.community.application;

import java.util.Optional;
import java.util.UUID;

import app.keylab.community.domain.Profiles;
import app.keylab.community.domain.UsernameProblem;
import app.keylab.community.domain.Usernames;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.stereotype.Service;

/**
 * ME-03 (US-24): whether a username is free, for the live check while the
 * member types. The member's own username counts as free: it is theirs.
 */
@PrimaryPort
@Service
public class CheckUsername {

    private final Profiles profiles;

    CheckUsername(Profiles profiles) {
        this.profiles = profiles;
    }

    /** Empty when the member may take this username. */
    public Optional<UsernameProblem> check(UUID member, String username) {
        Optional<UsernameProblem> unusable = Usernames.check(username);
        if (unusable.isPresent()) {
            return unusable;
        }
        return profiles.isTaken(username, member) ? Optional.of(UsernameProblem.TAKEN) : Optional.empty();
    }
}
