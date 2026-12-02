package app.keylab.community.query;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import app.keylab.shared.paging.Cursor;
import app.keylab.shared.paging.PageQuery;
import app.keylab.shared.paging.PageResult;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** A member's activity timeline (SOC-06), newest first, straight from {@code community.activity}. */
@Component
public class ActivityFeed {

    private final JdbcClient jdbc;

    ActivityFeed(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record Entry(UUID id, UUID actorId, String kind, String targetType, String targetId, Instant at) {
    }

    /** @throws IllegalArgumentException for a page token that is not from this list */
    @Transactional(readOnly = true)
    public PageResult<Entry> of(UUID actor, PageQuery page) {
        StringBuilder sql = new StringBuilder("SELECT * FROM community.activity WHERE actor_id = :actor");
        Map<String, Object> params = new HashMap<>();
        params.put("actor", actor);
        if (!page.isFirstPage()) {
            try {
                params.put("afterTime", Timestamp.from(Instant.parse(page.cursor().value(0))));
                params.put("afterId", UUID.fromString(page.cursor().value(1)));
            }
            catch (DateTimeParseException | IllegalArgumentException | IndexOutOfBoundsException ex) {
                throw new IllegalArgumentException("page_token is not from this list", ex);
            }
            sql.append(" AND (at, id) < (:afterTime, :afterId)");
        }
        sql.append(" ORDER BY at DESC, id DESC LIMIT :limit");
        params.put("limit", page.limit());
        List<Entry> rows = jdbc.sql(sql.toString()).params(params)
            .query((rs, n) -> new Entry(rs.getObject("id", UUID.class), rs.getObject("actor_id", UUID.class),
                    rs.getString("kind"), rs.getString("target_type"), rs.getString("target_id"),
                    rs.getTimestamp("at").toInstant()))
            .list();
        return PageResult.of(rows, page, (e) -> Cursor.of(e.at(), e.id()));
    }
}
