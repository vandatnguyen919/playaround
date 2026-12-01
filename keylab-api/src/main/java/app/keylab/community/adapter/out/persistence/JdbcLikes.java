package app.keylab.community.adapter.out.persistence;

import java.util.UUID;

import app.keylab.community.domain.Likes;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** {@link Likes} in {@code community.likes}. */
@Repository
class JdbcLikes implements Likes {

    private final JdbcClient jdbc;

    JdbcLikes(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean add(UUID member, UUID build) {
        return jdbc.sql("INSERT INTO community.likes (user_id, build_id) VALUES (?, ?) ON CONFLICT DO NOTHING")
            .params(member, build)
            .update() == 1;
    }

    @Override
    public boolean remove(UUID member, UUID build) {
        return jdbc.sql("DELETE FROM community.likes WHERE user_id = ? AND build_id = ?")
            .params(member, build)
            .update() == 1;
    }

    @Override
    public int count(UUID build) {
        return jdbc.sql("SELECT count(*) FROM community.likes WHERE build_id = ?")
            .param(build)
            .query(Integer.class)
            .single();
    }
}
