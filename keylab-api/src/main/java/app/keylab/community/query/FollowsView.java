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

/** SOC-08 and the follow counts (US-18): active follows only, newest first. */
@Component
public class FollowsView {

    private final JdbcClient jdbc;

    FollowsView(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** One person in a list, and when the follow started. */
    public record Person(UUID id, Instant since) {
    }

    public record Counts(int followers, int following) {
    }

    @Transactional(readOnly = true)
    public Counts counts(UUID member) {
        return jdbc.sql("""
                SELECT (SELECT count(*) FROM community.follows WHERE followee_id = :m AND status = 'active') AS followers,
                       (SELECT count(*) FROM community.follows WHERE follower_id = :m AND status = 'active') AS following
                """)
            .param("m", member)
            .query((rs, n) -> new Counts(rs.getInt("followers"), rs.getInt("following")))
            .single();
    }

    /** @throws IllegalArgumentException for a page token that is not from this list */
    @Transactional(readOnly = true)
    public PageResult<Person> followers(UUID member, PageQuery page) {
        return list("followee_id", "follower_id", member, page);
    }

    /** @throws IllegalArgumentException for a page token that is not from this list */
    @Transactional(readOnly = true)
    public PageResult<Person> following(UUID member, PageQuery page) {
        return list("follower_id", "followee_id", member, page);
    }

    private PageResult<Person> list(String self, String other, UUID member, PageQuery page) {
        StringBuilder sql = new StringBuilder("SELECT " + other + " AS id, created_at FROM community.follows WHERE "
                + self + " = :m AND status = 'active'");
        Map<String, Object> params = new HashMap<>();
        params.put("m", member);
        if (!page.isFirstPage()) {
            try {
                params.put("afterTime", Timestamp.from(Instant.parse(page.cursor().value(0))));
                params.put("afterId", UUID.fromString(page.cursor().value(1)));
            }
            catch (DateTimeParseException | IllegalArgumentException | IndexOutOfBoundsException ex) {
                throw new IllegalArgumentException("page_token is not from this list", ex);
            }
            sql.append(" AND (created_at, ").append(other).append(") < (:afterTime, :afterId)");
        }
        sql.append(" ORDER BY created_at DESC, ").append(other).append(" DESC LIMIT :limit");
        params.put("limit", page.limit());
        List<Person> rows = jdbc.sql(sql.toString()).params(params)
            .query((rs, n) -> new Person(rs.getObject("id", UUID.class), rs.getTimestamp("created_at").toInstant()))
            .list();
        return PageResult.of(rows, page, (p) -> Cursor.of(p.since(), p.id()));
    }
}
