package app.keylab.community.domain;

import java.util.UUID;

/** No collection the member owns has this id (SOC-10); someone else's reads the same. */
public class CollectionNotFound extends CommunityException {

    public CollectionNotFound(UUID id) {
        super("No collection " + id);
    }
}
