package app.keylab.moderation.featured;

import java.util.List;
import java.util.UUID;

import app.keylab.moderation.FeaturedBuilds;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** {@link FeaturedBuilds} from {@code moderation.featured_slots}. */
@Component
class JdbcFeaturedBuilds implements FeaturedBuilds {

    private final JdbcClient jdbc;

    JdbcFeaturedBuilds(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<UUID> inOrder() {
        return jdbc.sql("SELECT build_id FROM moderation.featured_slots ORDER BY slot").query(UUID.class).list();
    }
}
