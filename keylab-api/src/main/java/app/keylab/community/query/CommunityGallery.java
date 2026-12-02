package app.keylab.community.query;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import app.keylab.backoffice.SuspendedMembers;
import app.keylab.builds.BuildSummary;
import app.keylab.builds.BuildsApi;
import app.keylab.moderation.FeaturedBuilds;
import app.keylab.shared.paging.PageQuery;
import app.keylab.shared.paging.PageResult;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * SOC-11 (US-20): the community gallery. Featured is moderation's four slots
 * in order; new and popular page through everyone's public builds. Builds of
 * hidden authors (a private profile) and of suspended members never show.
 */
@Component
public class CommunityGallery {

    /** The gallery's three lists. */
    public enum Filter {
        FEATURED, NEW, POPULAR;

        /** @return null for a value that is not one of the three */
        public static Filter from(String value) {
            for (Filter f : values()) {
                if (f.name().equalsIgnoreCase(value)) {
                    return f;
                }
            }
            return null;
        }
    }

    private final BuildsApi builds;
    private final FeaturedBuilds featured;
    private final SuspendedMembers suspended;
    private final JdbcClient jdbc;

    CommunityGallery(BuildsApi builds, FeaturedBuilds featured, SuspendedMembers suspended, JdbcClient jdbc) {
        this.builds = builds;
        this.featured = featured;
        this.suspended = suspended;
        this.jdbc = jdbc;
    }

    /**
     * One page of the list. Featured is a single page of at most four.
     *
     * @throws IllegalArgumentException for a page token that is not from this list
     */
    public PageResult<BuildSummary> page(Filter filter, PageQuery page) {
        Set<UUID> hidden = hiddenAuthors();
        if (filter == Filter.FEATURED) {
            if (!page.isFirstPage()) {
                throw new IllegalArgumentException("featured has one page");
            }
            List<BuildSummary> rows = builds.visible(featured.inOrder(), null).stream()
                .filter((b) -> !hidden.contains(b.ownerId()))
                .toList();
            return new PageResult<>(rows, new PageResult.PageInfo(null, rows.size()));
        }
        return builds.gallery(filter == Filter.POPULAR, hidden, page);
    }

    private Set<UUID> hiddenAuthors() {
        Set<UUID> out = new HashSet<>(suspended.ids());
        out.addAll(jdbc.sql("SELECT user_id FROM community.profiles WHERE private").query(UUID.class).list());
        return out;
    }
}
