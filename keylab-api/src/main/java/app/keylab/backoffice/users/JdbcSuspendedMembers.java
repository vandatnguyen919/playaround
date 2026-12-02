package app.keylab.backoffice.users;

import java.util.Set;
import java.util.UUID;

import app.keylab.backoffice.SuspendedMembers;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** {@link SuspendedMembers} from {@code backoffice.suspended_users}. */
@Component
class JdbcSuspendedMembers implements SuspendedMembers {

    private final JdbcClient jdbc;

    JdbcSuspendedMembers(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Set<UUID> ids() {
        return Set.copyOf(jdbc.sql("SELECT user_id FROM backoffice.suspended_users").query(UUID.class).list());
    }
}
