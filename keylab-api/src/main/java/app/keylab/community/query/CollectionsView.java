package app.keylab.community.query;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import app.keylab.shared.paging.Cursor;
import app.keylab.shared.paging.PageQuery;
import app.keylab.shared.paging.PageResult;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Collections as profiles show them (SOC-04, SOC-05): public ones for
 * everyone, private ones for their owner only, newest first.
 */
@Component
public class CollectionsView {

    /** How many items a collection in a list carries, for its swatches. */
    public static final int PREVIEW = 4;

    private final JdbcClient jdbc;

    CollectionsView(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** One item: a build or a switch. */
    public record Item(UUID id, UUID buildId, String switchSlug, Instant addedAt) {
    }

    public record Row(UUID id, UUID ownerId, String name, String description, String visibility, int itemCount,
            Instant createdAt, Instant updatedAt, long version, List<Item> items) {
    }

    /** @throws IllegalArgumentException for a page token that is not from this list */
    @Transactional(readOnly = true)
    public PageResult<Row> ofOwner(UUID owner, boolean includePrivate, PageQuery page) {
        StringBuilder sql = new StringBuilder("""
                SELECT c.*, (SELECT count(*) FROM community.collection_items i WHERE i.collection_id = c.id) AS item_count
                FROM community.collections c WHERE c.owner_id = :owner
                """);
        Map<String, Object> params = new HashMap<>();
        params.put("owner", owner);
        if (!includePrivate) {
            sql.append(" AND c.visibility = 'public'");
        }
        if (!page.isFirstPage()) {
            try {
                params.put("afterTime", Timestamp.from(Instant.parse(page.cursor().value(0))));
                params.put("afterId", UUID.fromString(page.cursor().value(1)));
            }
            catch (DateTimeParseException | IllegalArgumentException | IndexOutOfBoundsException ex) {
                throw new IllegalArgumentException("page_token is not from this list", ex);
            }
            sql.append(" AND (c.created_at, c.id) < (:afterTime, :afterId)");
        }
        sql.append(" ORDER BY c.created_at DESC, c.id DESC LIMIT :limit");
        params.put("limit", page.limit());
        List<Row> rows = jdbc.sql(sql.toString()).params(params).query((rs, n) -> row(rs)).list();
        return PageResult.of(withItems(rows, PREVIEW), page, (r) -> Cursor.of(r.createdAt(), r.id()));
    }

    /** One collection with every item, if the viewer may see it. */
    @Transactional(readOnly = true)
    public Optional<Row> get(UUID id, UUID viewer) {
        List<Row> rows = jdbc.sql("""
                SELECT c.*, (SELECT count(*) FROM community.collection_items i WHERE i.collection_id = c.id) AS item_count
                FROM community.collections c
                WHERE c.id = :id AND (c.visibility = 'public' OR c.owner_id = :viewer)
                """)
            .param("id", id)
            .param("viewer", viewer)
            .query((rs, n) -> row(rs))
            .list();
        return withItems(rows, Integer.MAX_VALUE).stream().findFirst();
    }

    /** Whether the owner has any collection, and whether any of them is private (the tab's lock). */
    @Transactional(readOnly = true)
    public boolean hasPrivate(UUID owner) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM community.collections WHERE owner_id = ? AND visibility = 'private')")
            .param(owner).query(Boolean.class).single();
    }

    @Transactional(readOnly = true)
    public int count(UUID owner, boolean includePrivate) {
        return jdbc.sql("SELECT count(*) FROM community.collections WHERE owner_id = ?"
                + (includePrivate ? "" : " AND visibility = 'public'"))
            .param(owner).query(Integer.class).single();
    }

    private static Row row(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Row(rs.getObject("id", UUID.class), rs.getObject("owner_id", UUID.class), rs.getString("name"),
                rs.getString("description"), rs.getString("visibility"), rs.getInt("item_count"),
                rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant(),
                rs.getLong("version"), List.of());
    }

    private List<Row> withItems(List<Row> rows, int perCollection) {
        if (rows.isEmpty()) {
            return rows;
        }
        Map<UUID, List<Item>> items = new HashMap<>();
        jdbc.sql("""
                SELECT * FROM (
                  SELECT i.*, row_number() OVER (PARTITION BY i.collection_id ORDER BY i.added_at DESC, i.id DESC) AS n
                  FROM community.collection_items i WHERE i.collection_id IN (:ids)) x
                WHERE n <= :per ORDER BY added_at DESC, id DESC
                """)
            .param("ids", rows.stream().map(Row::id).toList())
            .param("per", perCollection)
            .query((rs, n) -> {
                items.computeIfAbsent(rs.getObject("collection_id", UUID.class), (k) -> new ArrayList<>())
                    .add(new Item(rs.getObject("id", UUID.class), rs.getObject("build_id", UUID.class),
                            rs.getString("switch_slug"), rs.getTimestamp("added_at").toInstant()));
                return null;
            })
            .list();
        return rows.stream()
            .map((r) -> new Row(r.id(), r.ownerId(), r.name(), r.description(), r.visibility(), r.itemCount(),
                    r.createdAt(), r.updatedAt(), r.version(), List.copyOf(items.getOrDefault(r.id(), List.of()))))
            .toList();
    }

    /** Every build id the rows name, to read them in one call. */
    public static List<UUID> buildIds(Collection<Row> rows) {
        return rows.stream().flatMap((r) -> r.items().stream()).map(Item::buildId)
            .filter(java.util.Objects::nonNull).distinct().toList();
    }

    public static List<String> switchSlugs(Collection<Row> rows) {
        return rows.stream().flatMap((r) -> r.items().stream()).map(Item::switchSlug)
            .filter(java.util.Objects::nonNull).distinct().toList();
    }
}
