package app.keylab.community.domain;

import java.util.UUID;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Outbound port: members' likes on builds (US-21). */
@SecondaryPort
public interface Likes {

    /** @return true when the like is new */
    boolean add(UUID member, UUID build);

    /** @return true when there was a like to remove */
    boolean remove(UUID member, UUID build);

    /** How many members like the build. */
    int count(UUID build);
}
