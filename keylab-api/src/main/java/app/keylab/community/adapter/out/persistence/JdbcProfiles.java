package app.keylab.community.adapter.out.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

import app.keylab.community.domain.Links;
import app.keylab.community.domain.Profile;
import app.keylab.community.domain.ProfileChangedMeanwhile;
import app.keylab.community.domain.ProfileFields;
import app.keylab.community.domain.Profiles;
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
                  avatar_color, joined_at, version
                FROM community.profiles WHERE user_id = ?
                """)
            .param(owner)
            .query(JdbcProfiles::row)
            .optional();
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

    private static Profile row(ResultSet rs, int n) throws SQLException {
        return new Profile(rs.getObject("user_id", UUID.class),
                new ProfileFields(rs.getString("display_name"), rs.getString("username"), rs.getString("bio"),
                        rs.getString("location"), new Links(rs.getString("website"), rs.getString("youtube"),
                                rs.getString("instagram"), rs.getString("discord"))),
                rs.getString("avatar_color"), rs.getTimestamp("joined_at").toInstant(), rs.getLong("version"));
    }
}
