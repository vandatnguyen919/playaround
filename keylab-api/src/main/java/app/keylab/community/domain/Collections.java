package app.keylab.community.domain;

import java.util.Optional;
import java.util.UUID;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Outbound port: members' collections and their items (US-22). */
@SecondaryPort
public interface Collections {

    /** What an item is: a build by id or a switch by slug. */
    enum Kind {
        BUILD, SWITCH
    }

    void add(UUID id, UUID owner, CollectionFields fields);

    Optional<CollectionHead> find(UUID id);

    /** @return false when the version moved meanwhile */
    boolean update(UUID id, long version, CollectionFields fields);

    void delete(UUID id);

    /**
     * Adds a build (by id) or a switch (by slug); exactly one is set.
     *
     * @return false when it is in the collection already
     */
    boolean addItem(UUID collection, UUID item, UUID buildId, String switchSlug);

    /** @return false when there was no such item */
    boolean removeItem(UUID collection, UUID item);
}
