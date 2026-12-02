package app.keylab.community.adapter.out.persistence;

import java.util.UUID;

import app.keylab.community.domain.Activities;
import app.keylab.shared.Ids;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** {@link Activities} in {@code community.activity}. */
@Repository
class JdbcActivities implements Activities {

    private final JdbcClient jdbc;

    JdbcActivities(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void add(UUID actor, String kind, String targetType, String targetId) {
        jdbc.sql("""
                INSERT INTO community.activity (id, actor_id, kind, target_type, target_id)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                """)
            .params(Ids.uuidV7(), actor, kind, targetType, targetId)
            .update();
    }
}
