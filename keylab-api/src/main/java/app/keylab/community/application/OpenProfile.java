package app.keylab.community.application;

import java.util.UUID;

import app.keylab.community.domain.Profile;
import app.keylab.community.domain.Profiles;
import app.keylab.community.domain.Usernames;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.stereotype.Service;

/**
 * The caller's profile (ME-01), made on first use: there is no sign-up step
 * in KeyLab, so the first read starts it from what Keycloak knows (its name
 * and username). The username is the Keycloak one when it fits the rules and
 * is free, else the same with a number on the end.
 */
@PrimaryPort
@Service
public class OpenProfile {

    private static final int ATTEMPTS = 50;

    private final Profiles profiles;

    OpenProfile(Profiles profiles) {
        this.profiles = profiles;
    }

    /**
     * @param name the Keycloak {@code name} claim, may be null
     * @param keycloakUsername the Keycloak {@code preferred_username}, may be null
     */
    public Profile of(UUID member, String name, String keycloakUsername) {
        return profiles.load(member).orElseGet(() -> start(member, name, keycloakUsername));
    }

    private Profile start(UUID member, String name, String keycloakUsername) {
        String suggestion = Usernames.suggest(keycloakUsername);
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            String username = attempt == 0 ? suggestion
                    : Usernames.withNumber(suggestion, attempt < 10 ? attempt + 1
                            : java.util.concurrent.ThreadLocalRandom.current().nextInt(100, 100_000));
            if (profiles.isTaken(username, member)) {
                continue;
            }
            profiles.addIfAbsent(Profile.first(member, name, username));
            // Either this insert or a concurrent first read made it; both are fine.
            var stored = profiles.load(member);
            if (stored.isPresent()) {
                return stored.get();
            }
        }
        throw new IllegalStateException("No free username found for a new member");
    }
}
