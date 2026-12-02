package app.keylab.community.domain;

import java.util.UUID;

/** A collection without its items: who owns it, what it says, and its version (the ETag). */
public record CollectionHead(UUID id, UUID owner, CollectionFields fields, long version) {
}
