package app.keylab.builds.domain;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Outbound port: whether a build's parts are offered today, each mod at a
 * level it offers, how they sound together (the BLD-10 recipe), and what
 * each part is called.
 */
@SecondaryPort
public interface PartsCatalog {

    /** Called only with parts whose own rules hold ({@link Parts#violations()} is empty). */
    PartsReview review(Parts parts);

    /** What the catalog calls each part, for the share card (US-11) and the parts list (US-10). */
    PartNames names(Parts parts);
}
