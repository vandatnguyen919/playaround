package app.keylab.builds.application;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import app.keylab.builds.domain.Build;
import app.keylab.builds.domain.BuildNotices;
import app.keylab.builds.domain.BuildRules;
import app.keylab.builds.domain.Builds;
import app.keylab.builds.domain.InvalidBuild;
import app.keylab.builds.domain.PartsCatalog;
import app.keylab.builds.domain.Violation;
import app.keylab.builds.domain.Visibility;
import app.keylab.shared.Ids;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * BLD-09 (US-13): after sign-up, saves the builds a guest kept in the browser,
 * up to {@value #MAX}. Each one is checked as BLD-02 checks a build, and all
 * of them are saved or none: one bad build answers 422 with every field to
 * fix, named {@code /builds/{i}/...}, so the browser keeps its copies. They
 * all start private, whatever the browser sent.
 */
@PrimaryPort
@Service
public class ImportGuestBuilds {

    public static final int MAX = 3;

    private final Builds builds;
    private final PartsCatalog catalog;
    private final BuildNotices notices;
    private final Clock clock;

    @Autowired
    ImportGuestBuilds(Builds builds, PartsCatalog catalog, BuildNotices notices) {
        this(builds, catalog, notices, Clock.systemUTC());
    }

    ImportGuestBuilds(Builds builds, PartsCatalog catalog, BuildNotices notices, Clock clock) {
        this.builds = builds;
        this.catalog = catalog;
        this.notices = notices;
        this.clock = clock;
    }

    /**
     * @return the new builds' ids, in the order sent
     * @throws InvalidBuild with every field to fix, across all the builds
     */
    @Transactional
    public List<UUID> importAll(UUID owner, List<BuildInput> inputs) {
        if (inputs.isEmpty()) {
            throw new InvalidBuild(List.of(new Violation("/builds", "required", "Send at least one build.")));
        }
        if (inputs.size() > MAX) {
            throw new InvalidBuild(List.of(new Violation("/builds", "too_many",
                    "Send at most " + MAX + " builds.")));
        }
        List<Violation> violations = new ArrayList<>();
        List<BuildRules.Checked> checked = new ArrayList<>();
        for (int i = 0; i < inputs.size(); i++) {
            BuildInput input = inputs.get(i);
            try {
                checked.add(BuildRules.check(input.name(), null, input.parts(), catalog, true));
            }
            catch (InvalidBuild invalid) {
                String prefix = "/builds/" + i;
                invalid.violations().forEach((v) -> violations.add(
                        new Violation(prefix + v.pointer(), v.code(), v.message())));
            }
        }
        if (!violations.isEmpty()) {
            throw new InvalidBuild(violations);
        }
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < inputs.size(); i++) {
            BuildInput input = inputs.get(i);
            Build build = Build.create(Ids.uuidV7(), owner, input.name(), Visibility.PRIVATE, input.parts(),
                    checked.get(i).review().keycaps(), checked.get(i).review().sound(), clock.instant());
            builds.add(build);
            notices.announce(build);
            ids.add(build.id());
        }
        return ids;
    }
}
