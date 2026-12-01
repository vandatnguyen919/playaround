package app.keylab.community.domain;

import java.util.UUID;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Outbound port: the activity timeline ({@code community.activity}, SOC-06). */
@SecondaryPort
public interface Activities {

    /**
     * Adds one entry. A build published, a person followed, a build liked or
     * a badge is added once; adding it again does nothing.
     *
     * @param kind published, tried, followed, liked, badge or collection
     * @param targetType build, switch, user, collection or badge
     */
    void add(UUID actor, String kind, String targetType, String targetId);
}
