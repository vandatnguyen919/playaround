package app.keylab.community.application;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

import app.keylab.community.domain.AlreadyCollected;
import app.keylab.community.domain.CollectionChangedMeanwhile;
import app.keylab.community.domain.CollectionFields;
import app.keylab.community.domain.CollectionHead;
import app.keylab.community.domain.CollectionNotFound;
import app.keylab.community.domain.Collections;
import app.keylab.community.domain.InvalidCollection;
import app.keylab.community.domain.KnownSwitches;
import app.keylab.community.domain.LikeableBuilds;
import app.keylab.community.domain.Violation;
import app.keylab.shared.Ids;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * SOC-10 (US-22): a member's collections. Only the owner writes one; to
 * anyone else it does not exist. Items are builds the owner may see (public,
 * or their own) and published switches, each once per collection.
 */
@PrimaryPort
@Service
public class KeepCollections {

    private final Collections collections;
    private final LikeableBuilds builds;
    private final KnownSwitches switches;

    KeepCollections(Collections collections, LikeableBuilds builds, KnownSwitches switches) {
        this.collections = collections;
        this.builds = builds;
        this.switches = switches;
    }

    @Transactional
    public UUID create(UUID owner, CollectionFields fields) {
        UUID id = Ids.uuidV7();
        collections.add(id, owner, fields.checked());
        return id;
    }

    /**
     * @param ifMatch checks the current version against the client's If-Match
     * @param change the fields after the patch
     */
    @Transactional
    public void edit(UUID owner, UUID id, Consumer<Long> ifMatch, UnaryOperator<CollectionFields> change) {
        CollectionHead head = owned(owner, id);
        ifMatch.accept(head.version());
        CollectionFields next = change.apply(head.fields()).checked();
        if (!collections.update(id, head.version(), next)) {
            throw new CollectionChangedMeanwhile();
        }
    }

    @Transactional
    public void delete(UUID owner, UUID id) {
        owned(owner, id);
        collections.delete(id);
    }

    /** @return the new item's id */
    @Transactional
    public UUID add(UUID owner, UUID id, Collections.Kind kind, String target) {
        owned(owner, id);
        UUID item = Ids.uuidV7();
        boolean added;
        if (kind == Collections.Kind.BUILD) {
            UUID build = parse(target);
            if (build == null || !builds.visibleTo(owner, build)) {
                throw targetNotFound("No build you can see has this id.");
            }
            added = collections.addItem(id, item, build, null);
        }
        else {
            if (target == null || !switches.isPublished(target)) {
                throw targetNotFound("No switch in the library has this slug.");
            }
            added = collections.addItem(id, item, null, target);
        }
        if (!added) {
            throw new AlreadyCollected();
        }
        return item;
    }

    /** Removing an item that is gone already is fine. */
    @Transactional
    public void remove(UUID owner, UUID id, UUID item) {
        owned(owner, id);
        collections.removeItem(id, item);
    }

    private CollectionHead owned(UUID owner, UUID id) {
        return collections.find(id).filter((c) -> c.owner().equals(owner))
            .orElseThrow(() -> new CollectionNotFound(id));
    }

    private static InvalidCollection targetNotFound(String message) {
        return new InvalidCollection(List.of(new Violation("/targetId", "target_not_found", message)));
    }

    private static UUID parse(String id) {
        try {
            return id == null ? null : UUID.fromString(id);
        }
        catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
