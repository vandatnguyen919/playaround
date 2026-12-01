package app.keylab.community.adapter.out.persistence;

import java.util.UUID;

import app.keylab.community.domain.Blocks;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** {@link Blocks} in {@code community.blocks}. */
@Repository
class JdbcBlocks implements Blocks {

    private final JdbcClient jdbc;

    JdbcBlocks(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void add(UUID blocker, UUID blocked) {
        jdbc.sql("INSERT INTO community.blocks (blocker_id, blocked_id) VALUES (?, ?) ON CONFLICT DO NOTHING")
            .params(blocker, blocked)
            .update();
    }

    @Override
    public void remove(UUID blocker, UUID blocked) {
        jdbc.sql("DELETE FROM community.blocks WHERE blocker_id = ? AND blocked_id = ?").params(blocker, blocked).update();
    }

    @Override
    public boolean has(UUID blocker, UUID blocked) {
        if (blocker == null || blocked == null) {
            return false;
        }
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM community.blocks WHERE blocker_id = ? AND blocked_id = ?)")
            .params(blocker, blocked)
            .query(Boolean.class)
            .single();
    }
}
