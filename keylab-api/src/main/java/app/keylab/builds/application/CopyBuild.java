package app.keylab.builds.application;

import java.time.Clock;
import java.util.UUID;

import app.keylab.builds.domain.Build;
import app.keylab.builds.domain.BuildNotFound;
import app.keylab.builds.domain.BuildNotices;
import app.keylab.builds.domain.Builds;
import app.keylab.shared.Ids;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * BLD-06 (US-15): copy someone's public build into my builds to remix it.
 * The copy is private, starts at version 1 and names its source in
 * copiedFrom. A private, deleted or unknown source is not found.
 */
@PrimaryPort
@Service
public class CopyBuild {

    private final Builds builds;
    private final BuildNotices notices;
    private final Clock clock;

    @Autowired
    CopyBuild(Builds builds, BuildNotices notices) {
        this(builds, notices, Clock.systemUTC());
    }

    CopyBuild(Builds builds, BuildNotices notices, Clock clock) {
        this.builds = builds;
        this.notices = notices;
        this.clock = clock;
    }

    /** @return the copy's id */
    @Transactional
    public UUID copy(UUID member, UUID source) {
        Build from = builds.load(source).orElseThrow(BuildNotFound::new);
        Build copy = Build.copyOf(from, Ids.uuidV7(), member, clock.instant());
        builds.add(copy);
        notices.announce(copy);
        return copy.id();
    }
}
