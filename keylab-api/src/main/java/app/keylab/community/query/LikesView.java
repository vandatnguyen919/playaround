package app.keylab.community.query;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import app.keylab.shared.paging.Cursor;
import app.keylab.shared.paging.PageQuery;
import app.keylab.shared.paging.PageResult;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** US-21: the Liked tab (SOC-03) and which builds in a list the viewer likes. */
@Component
public class LikesView {

    /** One like: the build and when. */
    public record Liked(UUID buildId, Instant at) {
    }

    private final JdbcClient jdbc;

    LikesView(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * The member's likes, newest first.
     *
     * @throws IllegalArgumentException for a page token that is not from this list
     */
    public PageResult<Liked> page(UUID member, PageQuery page) {
        StringBuilder sql = new StringBuilder("SELECT build_id, created_at FROM community.likes WHERE user_id = :member");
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
            sql.append(" AND (created_at, build_id) < (:afterTime, :afterId)");
        }
        sql.append(" ORDER BY created_at DESC, build_id DESC LIMIT :limit");
        params.put("limit", page.limit());
        List<Liked> rows = jdbc.sql(sql.toString()).params(params)
            .query((rs, n) -> new Liked(rs.getObject("build_id", UUID.class),
                    rs.getTimestamp("created_at").toInstant()))
            .list();
        return PageResult.of(rows, page, (row) -> Cursor.of(row.at(), row.buildId()));
    }

    /** Which of the builds the member likes; none for a guest. */
    public Set<UUID> likedAmong(UUID member, Collection<UUID> builds) {
        if (member == null || builds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(jdbc.sql("SELECT build_id FROM community.likes WHERE user_id = :member AND build_id IN (:ids)")
            .param("member", member)
            .param("ids", builds)
            .query(UUID.class)
            .list());
    }
}
