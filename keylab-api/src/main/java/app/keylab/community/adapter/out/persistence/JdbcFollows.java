package app.keylab.community.adapter.out.persistence;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import app.keylab.community.domain.Follows;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** {@link Follows} in {@code community.follows}. */
@Repository
class JdbcFollows implements Follows {

    private final JdbcClient jdbc;

    JdbcFollows(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Status> of(UUID follower, UUID followee) {
        if (follower == null) {
            return Optional.empty();
        }
        return jdbc.sql("SELECT status FROM community.follows WHERE follower_id = ? AND followee_id = ?")
            .params(follower, followee)
            .query(String.class)
            .optional()
            .map((s) -> Status.valueOf(s.toUpperCase(Locale.ROOT)));
    }

    @Override
    public boolean addIfAbsent(UUID follower, UUID followee, Status status) {
        return jdbc.sql("""
                INSERT INTO community.follows (follower_id, followee_id, status) VALUES (?, ?, ?)
                ON CONFLICT DO NOTHING
                """)
            .params(follower, followee, status.name().toLowerCase(Locale.ROOT))
            .update() == 1;
    }

    @Override
    public void remove(UUID follower, UUID followee) {
        jdbc.sql("DELETE FROM community.follows WHERE follower_id = ? AND followee_id = ?")
            .params(follower, followee)
            .update();
    }
}
