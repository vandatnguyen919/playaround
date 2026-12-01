package app.keylab.builds.application;

import java.util.UUID;

import app.keylab.builds.domain.Build;
import app.keylab.builds.domain.BuildNotFound;
import app.keylab.builds.domain.Builds;
import app.keylab.builds.domain.PartsCatalog;
import app.keylab.builds.domain.PartsList;
import app.keylab.builds.domain.PartsListView;
import app.keylab.builds.domain.Visibility;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

import org.springframework.stereotype.Service;

/**
 * BLD-07 (US-10): what to buy for a build, for the same people as BLD-03 (a
 * public build for anyone, a private one for its owner, 404 otherwise). The
 * names come from the catalog, retired parts included.
 */
@PrimaryPort
@Service
public class PartsLists {

    private final Builds builds;
    private final PartsCatalog catalog;

    PartsLists(Builds builds, PartsCatalog catalog) {
        this.builds = builds;
        this.catalog = catalog;
    }

    /** @throws BuildNotFound for an unknown, deleted, or someone else's private build */
    public PartsListView partsList(UUID viewer, UUID id) {
        Build build = builds.load(id)
            .filter((b) -> b.visibility() == Visibility.PUBLIC || b.isOwnedBy(viewer))
            .orElseThrow(BuildNotFound::new);
        PartsList list = PartsList.of(build.current(), catalog.names(build.current().parts()));
        return new PartsListView(list, build.version(), build.visibility() == Visibility.PUBLIC);
    }
}
