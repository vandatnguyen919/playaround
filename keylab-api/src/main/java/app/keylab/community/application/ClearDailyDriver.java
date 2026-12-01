package app.keylab.community.application;

import java.util.UUID;

import app.keylab.community.domain.Profiles;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** US-26: a build that left the public is unpinned from its owner's profile. */
@PrimaryPort
@Service
public class ClearDailyDriver {

    private final Profiles profiles;

    ClearDailyDriver(Profiles profiles) {
        this.profiles = profiles;
    }

    @Transactional
    public void of(UUID owner, UUID buildId) {
        profiles.clearPin(owner, buildId);
    }
}
