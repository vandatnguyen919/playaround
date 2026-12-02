package app.keylab.community.adapter.out.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

import app.keylab.community.domain.Avatar;
import app.keylab.community.domain.Links;
import app.keylab.community.domain.Profile;
import app.keylab.community.domain.ProfileChangedMeanwhile;
import app.keylab.community.domain.ProfileFields;
import app.keylab.community.domain.Profiles;
import app.keylab.community.domain.PublicTabs;
import app.keylab.community.domain.UsernameTaken;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * {@link Profiles} in {@code community.profiles}, by plain SQL. A save names
 * the row version the profile was loaded at, so one that lost a race touches
 * no row; the unique username index settles two members racing for one name.
 */
@Repository
class JdbcProfiles implements Profiles {

    private final JdbcClient jdbc;

    JdbcProfiles(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Profile> load(UUID owner) {
        return jdbc.sql("""
                SELECT user_id, username, display_name, bio, location, website, youtube, instagram, discord,
                  daily_driver_build_id, tab_builds, tab_liked, tab_collections, tab_activity,
                  avatar_color, avatar_url, avatar_upload_id, avatar_crop_x, avatar_crop_y, avatar_crop_size,
                  joined_at, version
                FROM community.profiles WHERE user_id = ?
                """)
            .param(owner)
            .query(JdbcProfiles::row)
            .optional();
    }

    private static final String COLUMNS = """
            SELECT user_id, username, display_name, bio, location, website, youtube, instagram, discord,
              daily_driver_build_id, tab_builds, tab_liked, tab_collections, tab_activity,
              avatar_color, avatar_url, avatar_upload_id, avatar_crop_x, avatar_crop_y, avatar_crop_size,
              joined_at, version
            FROM community.profiles
            """;

    @Override
    public Optional<Profile> byUsername(String username) {
        if (username == null) {
            return Optional.empty();
        }
        return jdbc.sql(COLUMNS + " WHERE username = ?")
            .param(username.toLowerCase(java.util.Locale.ROOT))
            .query(JdbcProfiles::row)
            .optional();
    }

    @Override
    public java.util.List<Profile> byOwners(java.util.Collection<UUID> owners) {
        if (owners.isEmpty()) {
            return java.util.List.of();
        }
        return jdbc.sql(COLUMNS + " WHERE user_id IN (:owners)")
            .param("owners", java.util.List.copyOf(owners))
            .query(JdbcProfiles::row)
            .list();
    }

    @Override
    public boolean isPrivate(UUID owner) {
        return jdbc.sql("SELECT private FROM community.profiles WHERE user_id = ?")
            .param(owner)
            .query(Boolean.class)
            .optional()
            .orElse(false);
    }

    @Override
    public boolean allowsTrySetup(UUID owner) {
        return jdbc.sql("SELECT allow_try_setup FROM community.profiles WHERE user_id = ?")
            .param(owner)
            .query(Boolean.class)
            .optional()
            .orElse(true);
    }

    @Override
    public boolean addIfAbsent(Profile profile) {
        ProfileFields f = profile.fields();
        // No conflict target: an existing row for the member or a taken username both skip the insert.
        return jdbc.sql("""
                INSERT INTO community.profiles (user_id, username, display_name, avatar_color)
                VALUES (:owner, :username, :name, :color)
                ON CONFLICT DO NOTHING
                """)
            .param("owner", profile.owner())
            .param("username", f.username())
            .param("name", f.displayName())
            .param("color", profile.avatarColor())
            .update() == 1;
    }

    @Override
    public boolean isTaken(String username, UUID except) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM community.profiles WHERE username = ? AND user_id <> ?)")
            .param(username)
            .param(except)
            .query(Boolean.class)
            .single();
    }

    @Override
    public void save(Profile profile) {
        ProfileFields f = profile.fields();
        int rows;
        try {
            rows = jdbc.sql("""
                    UPDATE community.profiles
                    SET username = :username, display_name = :name, bio = :bio, location = :location,
                      website = :website, youtube = :youtube, instagram = :instagram, discord = :discord,
                      daily_driver_build_id = :pin, tab_builds = :tabBuilds, tab_liked = :tabLiked,
                      tab_collections = :tabCollections, tab_activity = :tabActivity, avatar_color = :color,
                      updated_at = now(), version = version + 1
                    WHERE user_id = :owner AND version = :version
                    """)
                .param("username", f.username())
                .param("name", f.displayName())
                .param("bio", f.bio())
                .param("location", f.location())
                .param("website", f.links().website())
                .param("youtube", f.links().youtube())
                .param("instagram", f.links().instagram())
                .param("discord", f.links().discord())
                .param("pin", profile.dailyDriver())
                .param("color", profile.avatarColor())
                .param("tabBuilds", profile.tabs().builds())
                .param("tabLiked", profile.tabs().liked())
                .param("tabCollections", profile.tabs().collections())
                .param("tabActivity", profile.tabs().activity())
                .param("owner", profile.owner())
                .param("version", profile.version())
                .update();
        }
        catch (DuplicateKeyException taken) {
            throw new UsernameTaken(f.username());
        }
        if (rows == 0) {
            throw new ProfileChangedMeanwhile();
        }
    }

    @Override
    public void clearPin(UUID owner, UUID buildId) {
        jdbc.sql("""
                UPDATE community.profiles SET daily_driver_build_id = NULL, updated_at = now(), version = version + 1
                WHERE user_id = ? AND daily_driver_build_id = ?
                """)
            .params(owner, buildId)
            .update();
    }

    @Override
    public void saveAvatar(UUID owner, Avatar avatar) {
        jdbc.sql("""
                UPDATE community.profiles
                SET avatar_url = :url, avatar_upload_id = :upload, avatar_crop_x = :x, avatar_crop_y = :y,
                  avatar_crop_size = :size, updated_at = now(), version = version + 1
                WHERE user_id = :owner
                """)
            .param("url", avatar == null ? null : avatar.url())
            .param("upload", avatar == null ? null : avatar.uploadId())
            .param("x", avatar == null ? null : avatar.crop().x())
            .param("y", avatar == null ? null : avatar.crop().y())
            .param("size", avatar == null ? null : avatar.crop().size())
            .param("owner", owner)
            .update();
    }

    private static Profile row(ResultSet rs, int n) throws SQLException {
        return new Profile(rs.getObject("user_id", UUID.class),
                new ProfileFields(rs.getString("display_name"), rs.getString("username"), rs.getString("bio"),
                        rs.getString("location"), new Links(rs.getString("website"), rs.getString("youtube"),
                                rs.getString("instagram"), rs.getString("discord"))),
                rs.getObject("daily_driver_build_id", UUID.class),
                new PublicTabs(rs.getBoolean("tab_builds"), rs.getBoolean("tab_liked"),
                        rs.getBoolean("tab_collections"), rs.getBoolean("tab_activity")),
                rs.getString("avatar_color"), avatar(rs), rs.getTimestamp("joined_at").toInstant(),
                rs.getLong("version"));
    }

    private static Avatar avatar(ResultSet rs) throws SQLException {
        String url = rs.getString("avatar_url");
        return url == null ? null : new Avatar(url, rs.getObject("avatar_upload_id", UUID.class),
                new Avatar.Crop(rs.getInt("avatar_crop_x"), rs.getInt("avatar_crop_y"), rs.getInt("avatar_crop_size")));
    }
}
