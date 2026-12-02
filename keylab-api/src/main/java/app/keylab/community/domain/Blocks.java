package app.keylab.community.domain;

import java.util.UUID;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Outbound port: who blocked whom (US-23). */
@SecondaryPort
public interface Blocks {

    void add(UUID blocker, UUID blocked);

    void remove(UUID blocker, UUID blocked);

    /** Whether {@code blocker} blocked {@code blocked}; false for a guest. */
    boolean has(UUID blocker, UUID blocked);
}
