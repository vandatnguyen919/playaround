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

/** SOC-13 (US-23): the people a member blocked, newest first. */
@Component
public class BlocksView {

    /** One block: whom and when. */
    public record Blocked(UUID user, Instant at) {
    }

    private final JdbcClient jdbc;

    BlocksView(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @throws IllegalArgumentException for a page token that is not from this list */
    public PageResult<Blocked> page(UUID member, PageQuery page) {
        StringBuilder sql = new StringBuilder("SELECT blocked_id, created_at FROM community.blocks WHERE blocker_id = :member");
        Map<String, Object> params = new HashMap<>();
        params.put("member", member);
        if (!page.isFirstPage()) {
            Cursor cursor = page.cursor();
            try {
                params.put("afterTime", Timestamp.from(Instant.parse(cursor.value(0))));
                params.put("afterId", UUID.fromString(cursor.value(1)));
            }
            catch (DateTimeParseException | IndexOutOfBoundsException ex) {
                throw new IllegalArgumentException("page_token is not from this list", ex);
            }
            sql.append(" AND (created_at, blocked_id) < (:afterTime, :afterId)");
        }
        sql.append(" ORDER BY created_at DESC, blocked_id DESC LIMIT :limit");
        params.put("limit", page.limit());
        List<Blocked> rows = jdbc.sql(sql.toString()).params(params)
            .query((rs, n) -> new Blocked(rs.getObject("blocked_id", UUID.class), rs.getTimestamp("created_at").toInstant()))
            .list();
        return PageResult.of(rows, page, (row) -> Cursor.of(row.at(), row.user()));
    }
}
