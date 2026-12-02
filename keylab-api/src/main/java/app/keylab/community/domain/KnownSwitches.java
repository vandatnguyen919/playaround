package app.keylab.community.domain;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Outbound port: whether a switch is in the public library (US-22). The catalog module answers. */
@SecondaryPort
public interface KnownSwitches {

    boolean isPublished(String slug);
}
