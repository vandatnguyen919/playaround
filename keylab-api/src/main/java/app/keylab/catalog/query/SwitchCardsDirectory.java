package app.keylab.catalog.query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import app.keylab.catalog.SwitchCards;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** {@link SwitchCards}: straight from {@code catalog.switches}. */
@Component
class SwitchCardsDirectory implements SwitchCards {

    private final JdbcClient jdbc;

    SwitchCardsDirectory(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SwitchCard> bySlug(Collection<String> slugs) {
        if (slugs.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("""
                SELECT id, slug, name, brand, type, profile, stem_color, force_g, actuation_mm, travel_mm, sound_status
                FROM catalog.switches WHERE slug IN (:slugs) AND published_at IS NOT NULL
                """)
            .param("slugs", List.copyOf(slugs))
            .query((rs, n) -> new SwitchCard(rs.getObject("id", UUID.class), rs.getString("slug"),
                    rs.getString("name"), rs.getString("brand"), rs.getString("type"), rs.getString("profile"),
                    rs.getString("stem_color"), rs.getBigDecimal("force_g"), rs.getBigDecimal("actuation_mm"),
                    rs.getBigDecimal("travel_mm"), rs.getString("sound_status")))
            .list();
    }
}
