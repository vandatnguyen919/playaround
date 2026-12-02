package app.keylab.community.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import app.keylab.community.domain.CollectionFields;
import app.keylab.community.domain.CollectionHead;
import app.keylab.community.domain.Collections;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** {@link Collections} in {@code community.collections} and {@code collection_items}. */
@Repository
class JdbcCollections implements Collections {

    private final JdbcClient jdbc;

    JdbcCollections(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void add(UUID id, UUID owner, CollectionFields f) {
        jdbc.sql("INSERT INTO community.collections (id, owner_id, name, description, visibility) VALUES (?, ?, ?, ?, ?)")
            .params(id, owner, f.name(), f.description(), f.visibility())
            .update();
    }

    @Override
    public Optional<CollectionHead> find(UUID id) {
        return jdbc.sql("SELECT id, owner_id, name, description, visibility, version FROM community.collections WHERE id = ?")
            .param(id)
            .query((rs, n) -> new CollectionHead(rs.getObject("id", UUID.class), rs.getObject("owner_id", UUID.class),
                    new CollectionFields(rs.getString("name"), rs.getString("description"), rs.getString("visibility")),
                    rs.getLong("version")))
            .optional();
    }

    @Override
    public boolean update(UUID id, long version, CollectionFields f) {
        return jdbc.sql("""
                UPDATE community.collections SET name = ?, description = ?, visibility = ?, updated_at = now(),
                  version = version + 1
                WHERE id = ? AND version = ?
                """)
            .params(f.name(), f.description(), f.visibility(), id, version)
            .update() == 1;
    }

    @Override
    public void delete(UUID id) {
        jdbc.sql("DELETE FROM community.collections WHERE id = ?").param(id).update();
    }

    @Override
    public boolean addItem(UUID collection, UUID item, UUID buildId, String switchSlug) {
        boolean added = jdbc.sql("""
                INSERT INTO community.collection_items (id, collection_id, build_id, switch_slug) VALUES (?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                """)
            .params(item, collection, buildId, switchSlug)
            .update() == 1;
        if (added) {
            touch(collection);
        }
        return added;
    }

    @Override
    public boolean removeItem(UUID collection, UUID item) {
        boolean removed = jdbc.sql("DELETE FROM community.collection_items WHERE collection_id = ? AND id = ?")
            .params(collection, item)
            .update() == 1;
        if (removed) {
            touch(collection);
        }
        return removed;
    }

    /** An item change is a change of the collection: its version, and so its ETag, move. */
    private void touch(UUID collection) {
        jdbc.sql("UPDATE community.collections SET updated_at = now(), version = version + 1 WHERE id = ?")
            .param(collection)
            .update();
    }
}
