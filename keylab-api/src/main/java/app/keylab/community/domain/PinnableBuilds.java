package app.keylab.community.domain;

import java.util.UUID;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Outbound port: which builds a member may pin as their daily driver (US-26). The builds module answers. */
@SecondaryPort
public interface PinnableBuilds {

    /** Whether the build is the owner's, public and not deleted. */
    boolean isPublicBuildOf(UUID owner, UUID buildId);
}
