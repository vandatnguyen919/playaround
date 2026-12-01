package app.keylab.community.domain;

import java.util.Optional;
import java.util.UUID;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Outbound port: who follows whom ({@code community.follows}, US-18). */
@SecondaryPort
public interface Follows {

    enum Status {
        ACTIVE, REQUESTED
    }

    /** The follow from one member to another, if any. */
    Optional<Status> of(UUID follower, UUID followee);

    /**
     * Starts a follow unless there is one already.
     *
     * @return true when this call made it
     */
    boolean addIfAbsent(UUID follower, UUID followee, Status status);

    /** Ends a follow or a request; nothing when there is none. */
    void remove(UUID follower, UUID followee);
}
